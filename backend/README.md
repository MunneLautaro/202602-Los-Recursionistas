# Backend

## Configuracion local

La configuracion se mantiene en `src/main/resources/application.yml` porque
representa mejor las secciones anidadas de Spring y de scraping que un archivo
`.properties`. El YAML importa opcionalmente `backend/.env` cuando la
aplicacion se ejecuta desde `backend/`; las variables del entorno del sistema
siguen teniendo prioridad.

Para configurar una instalacion nueva:

1. Copiar `.env.example` como `.env`.
2. Completar `FOOTBALL_DATA_API_KEY` con el token personal de
   [football-data.org](https://www.football-data.org/client/register).
3. Ajustar las credenciales de PostgreSQL y el resto de valores si hace falta.
4. Ejecutar Gradle desde `backend/` (`./gradlew bootRun` o `gradlew.bat bootRun`).

`.env` esta excluido de Git para no publicar credenciales. `WHOSCORED_ALLOWED_LEAGUES`
acepta IDs separados por comas; vacío significa que no se restringen ligas.
Al arrancar, la carga inicial sincroniza Football Data y luego descubre y
vincula las ligas, equipos y jugadores de WhoScored antes de cargar sus
estadisticas. `FOOTBALL_DATA_STARTUP_ENABLED=false` y
`WHOSCORED_STARTUP_ENABLED=false` desactivan cada etapa por separado.

## Cotizaciones

El historial se consulta en `GET /players/{id}/quotes` con filtros inclusivos
`desde`/`hasta` y paginacion (tamano predeterminado 12). El ranking paginado
esta disponible en `GET /players/ranking` y acepta `ligaId` y `posicion`.
`POST /quotes/recalculate` es público para facilitar las pruebas, responde
`202` y ejecuta el recálculo en segundo plano; una ejecución concurrente
responde `409`.

La estrategia activa se configura con `COTIZACION_ESTRATEGIA_ACTIVA` y puede
ser `PERFORMANCE_GENERAL` o `PERFORMANCE_POR_POSICION`. El scheduler semanal
se controla con `COTIZACION_SCHEDULER_ENABLED` y
`COTIZACION_SCHEDULER_CRON` (por defecto, domingos a las 04:00 de
`America/Argentina/Buenos_Aires`).

## Rendimiento del ranking

`GET /players/ranking` lista los jugadores cuya cotización vigente (la última
por `timestamp_calculo DESC, id DESC`, la misma que usa el mercado) fue
calculada con la estrategia activa. El valor anterior es la cotización
inmediatamente previa, de cualquier estrategia. Cambiar la estrategia no
recalcula: el ranking puede quedar vacío hasta el próximo
`POST /quotes/recalculate`.

### SLA

| Escenario | Objetivo |
|---|---|
| Caché caliente (consulta ya cacheada) | p95 < 200 ms |
| Caché fría (primera consulta tras invalidar) | p95 < 1 s |

### Caché

Spring Cache con Caffeine en memoria (`spring.cache.*` en `application.yml`).
La caché `ranking` usa como clave los parámetros de la consulta (liga,
posición, página y tamaño); no incluye la estrategia activa. Los tres
`recalcular` públicos, `asegurarCotizacionInicial` y el cambio de estrategia
invalidan toda la caché después del commit. `CACHE_CAFFEINE_SPEC` ajusta el
tamaño y la expiración (por defecto
`maximumSize=500,expireAfterWrite=10m,recordStats`); la expiración es solo una
red de seguridad. Los hits y misses se publican en `/actuator/prometheus`
(`cache_gets_total{cache="ranking"}`).

### Cómo se mide

Con el backend levantado contra PostgreSQL local, un script de PowerShell
(`Stopwatch` + `Invoke-WebRequest`) envía 200 requests secuenciales que
recorren 18 combinaciones: sin filtro, `ligaId=14`, `ligaId=11`,
`posicion=Defence`, `posicion=Offence` y `ligaId=13&posicion=Midfield`, cada
una con páginas 0 a 2. Los percentiles se calculan por rango más cercano.
Para medir con caché fría, cada request va precedido de un
`PUT /api/admin/cotizacion/estrategia` con la estrategia ya activa: es
idempotente, pero invalida la caché. Las mediciones incluyen el overhead
del cliente, que es de unos 18 ms en p95 (medido contra `/actuator/health`).

### Resultados (1/12/2026, PostgreSQL 18 local, 2.407 jugadores)

| Escenario | p50 | p95 |
|---|---|---|
| Antes: `ROW_NUMBER()` sobre toda la tabla, sin caché | 28,6–29,1 ms | 37,6–38,9 ms |
| Después, query nueva sin caché (`maximumSize=0`) | 23,3–24,7 ms | 43,1–44,9 ms |
| Después, caché fría | 22,7–24,2 ms | 42,4–45,2 ms |
| Después, caché caliente | 14,1–15,7 ms | 17,7–19,3 ms |
| Piso del cliente (`/actuator/health`) | 15,5–17,7 ms | 18,4–18,7 ms |

Los dos SLA se cumplen. Con caché caliente, la latencia medida es
indistinguible del piso del cliente. Con el volumen actual (unas 2.600
cotizaciones) la query nueva no mejora el p95 sin caché, por el plan genérico
que se describe más abajo. La mejora de la query aparece cuando crece el
historial de cotizaciones.

### Planes de ejecución (`EXPLAIN (ANALYZE, BUFFERS)`, resumen)

| Query | Datos reales (2.417 cotizaciones) | Sintético (120.350 cotizaciones, 50 por jugador) |
|---|---|---|
| Antes: CTE con `ROW_NUMBER()` | 9,8 ms sin filtro; 24,3 ms liga + posición | 164–200 ms |
| `DISTINCT ON` | 1,7 ms sin filtro; 1,2 ms con filtro | 116 ms sin filtro; 123 ms con filtro |
| `JOIN LATERAL ... LIMIT 2` con pivot | 6,7 ms; 2,0 ms | 11,3 ms; 2,3 ms |
| **`JOIN LATERAL ... LIMIT 1` (vigente) + `OFFSET 1 LIMIT 1` (anterior)** | 4,4 ms; 1,9 ms | **10,7 ms; 2,2 ms** |

- `ROW_NUMBER()` y `DISTINCT ON` recorren y ordenan toda la tabla en cada
  request, así que su costo crece con el historial. `DISTINCT ON` solo gana
  mientras la tabla es diminuta.
- El `LATERAL` elegido hace una búsqueda en el índice por jugador para la
  vigente (filtrada por estrategia) y otra solo para los jugadores que
  califican. Su costo depende de los jugadores filtrados, no del historial.
  La consulta y el `countQuery` comparten el mismo `FROM` y `WHERE`.
- Con `PREPARE` sobre la tabla real, el plan personalizado tarda 5,0 ms en la
  consulta y 3,1 ms en el conteo. El plan genérico, que pgjdbc usa desde la
  quinta ejecución, tarda unos 21 ms en cada una. El patrón
  `(:ligaId IS NULL OR ...)` hace que el planificador estime 24 jugadores y
  elija un nested loop contra `equipos` (unos 16 ms fijos que no dependen del
  historial). Ese patrón se conserva sin cambios; la caché lo absorbe.

### Índice

`idx_cotizacion_jugador_timestamp_id (jugador_id, timestamp_calculo DESC, id DESC)`
reemplaza a `idx_cotizacion_jugador_timestamp (jugador_id, timestamp_calculo DESC)`.
Coincide exactamente con el orden de la vigente, así que las búsquedas
`LIMIT 1` / `OFFSET 1 LIMIT 1` no necesitan ordenar nada en memoria. Con
120.350 filas, el `LATERAL` pasa de 13,9 a 10,7 ms, la variante `LIMIT 2` de
50,2 a 11,3 ms y el conteo de 7,9 a 5,7 ms. Un índice que empiece por
`estrategia_usada` no aporta: el filtro aplica solo a la fila vigente, y el
planificador no lo usó en ningún caso.

`ddl-auto: update` crea el índice nuevo, pero no elimina el anterior. En las
bases existentes hay que borrarlo a mano:

```sql
DROP INDEX IF EXISTS idx_cotizacion_jugador_timestamp;
```

## Métricas avanzadas

`GET /api/admin/observabilidad/rendimiento` (solo `ROLE_ADMIN`, sin
parámetros) devuelve un JSON para el panel de administración con:

- `global`: total de requests, p50/p95/p99 en ms y tasas de error 4xx y 5xx.
- `endpoints`: los 10 endpoints con más requests, con cantidad, tasas de error
  y p50/p95/p99. Los percentiles de cada endpoint suman los buckets de todos
  sus status; nunca se promedian percentiles. Se excluyen `/actuator/**` y
  `/api/admin/observabilidad/**`, igual que en `/tecnico`.
- `slaRanking`: el SLA de `GET /players/ranking`. Informa el objetivo de p95
  (`OBSERVABILIDAD_SLA_RANKING_P95_MS`, 200 ms por defecto), el p95 medido, la
  proporción de requests dentro del objetivo y dentro de 1 s, y la cantidad de
  muestras. `cumple` es `true` si el p95 no supera el objetivo, es decir, si
  al menos el 95 % de las muestras quedó dentro de él. Es `null` sin muestras.
- `cacheRanking`: hits (`aciertos`), misses (`fallos`), tasa de aciertos
  (`null` si no hubo consultas) y entradas actuales de la caché `ranking`.

Los percentiles son **aproximados**. Se estiman con los buckets del histograma
de `http.server.requests`, interpolando linealmente dentro de cada bucket, con
el mismo criterio que `histogram_quantile`. Los buckets van de 1 ms a 30 s,
más los límites exactos del objetivo y de 1 s (`management.metrics.distribution`
en `application.yml`). Los conteos se acumulan **desde el último reinicio**:
no es una ventana de tiempo.

Los mismos datos se consultan en `/actuator/prometheus`, en la serie
`http_server_requests_seconds_bucket`, con `le="0.2"` y `le="1.0"` entre sus
límites. Por ejemplo, con un servidor Prometheus (sin `rate` el resultado
equivale al del endpoint; con `rate` se obtiene una ventana de tiempo):

```promql
# p95 del ranking desde el último reinicio (el mismo cálculo que el endpoint)
histogram_quantile(0.95, sum by (le) (
  http_server_requests_seconds_bucket{method="GET", uri="/players/ranking"}))

# p95 del ranking en los últimos 5 minutos
histogram_quantile(0.95, sum by (le) (
  rate(http_server_requests_seconds_bucket{method="GET", uri="/players/ranking"}[5m])))

# Proporción de requests del ranking dentro de 200 ms
sum(rate(http_server_requests_seconds_bucket{uri="/players/ranking", le="0.2"}[5m]))
  / sum(rate(http_server_requests_seconds_count{uri="/players/ranking"}[5m]))

# Tasa de aciertos de la caché
sum(rate(cache_gets_total{cache="ranking", result="hit"}[5m]))
  / sum(rate(cache_gets_total{cache="ranking"}[5m]))
```

## Ingesta WhoScored

`IngestaWhoscoredService` procesa jugadores activos con `idWhoscored` y
permite alcances completos o acotados a liga, equipo o jugador. La temporada
se toma de `application.yml`; las apariciones fuera del rango, sin partido o
con cero minutos se registran como anomalías y no se persisten.

Las estadísticas se combinan dentro del adapter `whoscored` y se guardan con
upsert por `(jugador_id, partido_whoscored_id)`. Las ejecuciones activas
bloquean una segunda ejecución y registran el rechazo. Las operaciones de
ingesta deben exponerse únicamente a usuarios con `ROLE_ADMIN`.

Playwright se mantiene aislado en `adapter/whoscored`. WhoScored no ofrece un
contrato estable y puede responder con anti-bot o cambiar su estructura; la
prueba real es opcional, debe etiquetarse `real-web` y no forma parte del build
normal ni debe usarse para evadir protecciones de la fuente.

## Mercado de tokens

El mercado opera exclusivamente con créditos ficticios y usa la cotización
vigente al crear cada orden; el precio capturado no cambia durante su
ejecución. Las órdenes de compra y venta se reservan de forma transaccional y
se procesan con matching FIFO, incluyendo ejecuciones parciales.

La liquidez inicial emite 100 tokens por jugador activo con cotización vigente.
La inicialización es idempotente y no reemplaza órdenes existentes. No se
ofrecen cancelaciones, vencimientos, comisiones, precios límite ni pagos
reales. Las transacciones y auditorías se registran como historial
append-only, y las consultas de órdenes e historial son paginadas con tamaño
predeterminado 12.
