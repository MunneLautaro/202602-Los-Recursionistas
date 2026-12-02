<!--
Sync Impact Report (temporal; eliminar antes del commit de la enmienda)
- Cambio de versión: 2.10.0 -> 2.11.0 (MINOR: nueva entrada de requisitos no
  funcionales, nuevas dependencias aprobadas y expansión material de los
  Principios VII y XIV; no se eliminan ni redefinen reglas existentes).
- Principios modificados:
  - Principio VII — Testing obligatorio: se agrega la excepción acotada
    `service/RankingCacheTest` con contexto Spring mínimo
    (`@SpringJUnitConfig`, sin `@SpringBootTest`).
  - Principio XIV — Sistema de cotización con estrategia intercambiable: se
    agrega la subsección "Ranking de jugadores" (cotización vigente, filtro por
    estrategia activa, sin recálculo al cambiar la estrategia).
- Secciones modificadas:
  - Stack tecnológico: se aprueban `spring-boot-starter-cache` y
    `caffeine` (única implementación de caché).
- Secciones agregadas: Requisitos no funcionales > Caché.
- Secciones eliminadas: ninguna.
- Plantillas (.specify/templates/*): no requieren cambios; leen la
  constitution en tiempo de ejecución.
- Seguimiento: la restricción de ubicación de las anotaciones de caché es
  verificable con ArchUnit; si se incorpora a `ArquitecturaCapasTest`, MUST
  hacerse en el mismo PR que implemente la feature (Governance).
- TODO diferidos: ninguno.
-->

# Constitution — Valoración de Mercado de Jugadores de Fútbol

**Versión:** 2.11.0
**Fecha de ratificación:** 2026-09-15
**Última modificación:** 2026-12-01

**Resumen del cambio 2.11.0:** Se habilita la optimización del ranking de
jugadores de la Entrega 3 ("Optimizar Ranking de jugadores según estrategia
activa para alta frecuencia de consultas") y la capa de caché obligatoria de
los puntos 5.3 y 5.4 del documento de visión. Se aprueban
`spring-boot-starter-cache` y `caffeine` en el stack; Caffeine es la única
implementación de caché aprobada. Se agrega el requisito no funcional "Caché":
abstracción de Spring Cache con Caffeine en memoria por instancia,
`@EnableCaching` y `CacheManager` en `configuration/`, anotaciones de caché
solo en métodos públicos de `service/impl`, parámetros externalizados en
`application.yml`, invalidación obligatoria después del commit y estadísticas
publicadas vía Micrometer. Se amplía el Principio XIV con las reglas del
ranking de `GET /players/ranking`: se construye con la cotización vigente de
cada jugador e incluye solo las calculadas con la estrategia activa. Se amplía
el Principio VII con una excepción acotada que admite
`service/RankingCacheTest` con un contexto Spring mínimo.

**Resumen del cambio 2.10.0:** Se habilita la auditoría de web services de la
Entrega 3 ("Loguear <timestamp, user, operación/método, parámetros,
tiempoDeEjecución> de los servicios publicados con Spring utilizando
Log4j/logback") y el Correlation ID pedido en el punto 5.1 del documento de
visión. Se aprueba `spring-boot-starter-aspectj` en el stack. Se agrega al
Principio I el paquete de primer nivel `auditoria`, sin dependencias entrantes
y sin dependencias hacia `controller`, `service`, `persistence`, `adapter`,
`scheduler`, `security` ni `configuration`. Se agrega el requisito no funcional
"Auditoría de web services": logger `AUDITORIA` sobre Logback, archivo JSON
propio con rotación diaria, enmascarado de datos sensibles y omisión de
objetos de infraestructura e identidad. Se concreta el Correlation ID dentro de
Observabilidad. Se amplía el Principio VII con una excepción acotada que admite
`auditoria/AuditoriaWebServiceAspectoTest`. Esta auditoría es un registro
técnico de invocaciones y no reemplaza la auditoría financiera del Principio
XVI.

**Resumen del cambio 2.9.0:** Se amplía la política de Observabilidad con una
excepción acotada que habilita la feature 013. Se admiten endpoints REST
administrativos bajo `/api/admin/observabilidad/**`, solo con `ROLE_ADMIN`.
Esos endpoints resumen, en modo de solo lectura, datos que ya publican
Actuator y Micrometer, junto con agregados de datos de negocio persistidos,
para el panel de administración. Motivo: el panel necesita un contrato tipado
y estable sin que el frontend dependa del formato interno de Actuator. Actuator
sigue siendo el único mecanismo para exponer endpoints de monitoreo de
propósito general.

**Resumen del cambio 2.8.0:** Se habilita la feature de observabilidad de la
Entrega 3. Se aprueban `spring-boot-starter-actuator` y
`micrometer-registry-prometheus` en el stack del backend. Se reemplaza el
requisito genérico de Observabilidad por una política declarativa y
verificable: Actuator como único mecanismo bajo `/actuator`, lista cerrada de
endpoints expuestos (`health`, `info`, `metrics`, `prometheus`), `health` como
único endpoint público y sin detalles, `ROLE_ADMIN` para el resto, Micrometer
como única librería de métricas y prohibición de exponer secretos o datos
personales. Se amplía el Principio VII con una excepción acotada que admite
`observabilidad/ObservabilidadSeguridadTest`, porque la exposición de Actuator
es un riesgo de seguridad que no puede verificarse con tests de `model` ni
`service`.

**Resumen del cambio 2.7.0:** Se enmienda el Principio XIV para reconocer la base
de datos como fuente primaria de la estrategia activa de cotización, con fallback
al valor de `cotizacion.estrategia.activa` en `application.yml` cuando no existe
ninguna estrategia persistida. Se establece que `CotizacionService` MUST resolver
la estrategia activa en tiempo de ejecución (no en tiempo de inyección), y que
todo cambio de estrategia desde el panel administrativo MUST persistirse y
sobrevivir al reinicio del sistema. Se actualiza el Principio VII para incluir
`EstrategiaAdminServiceTest` en el alcance obligatorio de tests de `service`.

**Resumen del cambio 2.6.0:** Se declara una matriz verificable de dependencias
entre capas alineada con `ArquitecturaCapasTest`, se incorpora ArchUnit a la suite
obligatoria, se corrige la ubicación JWT y de excepciones personalizadas, y se
endurecen Governance, stack tecnológico y calidad sobre la relación entre la
constitution y las reglas ejecutables de arquitectura.

**Resumen del cambio 2.0.0:** Se establece `adapter/` como única ubicación backend
para integraciones con sistemas externos. Se eliminan `client/` y `gateway/` como
alternativas estructurales, se exige un subpaquete por fuente externa y se refuerzan
los contratos por puertos, el aislamiento de DTOs y excepciones, la configuración
global, las verificaciones de refactors y las reglas de scraping con Playwright.

**Resumen del cambio 1.7.0:** Se incorpora el Principio XI — Desarrollo estrictamente acotado (No Over-Engineering / YAGNI) prohibiendo la creación anticipada de código, clases, métodos, DTOs, configuraciones o tests no solicitados explícitamente.

**Resumen del cambio 1.6.0:** Se eliminan las validaciones de formato de texto del modelo asignándolas a los DTOs/controllers, y se restringe la capa de tests de modelo únicamente a entidades con lógica/métodos de negocio reales (sin tests para entidades no iniciadas ni DTOs/anotaciones de Lombok).

**Resumen del cambio 1.5.0:** Se restringe la jerarquía de tests únicamente a los paquetes `model` y `service`, eliminando pruebas redundantes de infraestructura, seguridad y contexto básico.

**Resumen del cambio 1.4.0:** Se aclara que todo caso de uso tiene contrato en
`service/interfaces` e implementación en `service/impl`, incluyendo los
adaptadores de identidad que implementan contratos de Spring. Los repositorios
de dominio se desacoplan del mecanismo de persistencia mediante DAOs bajo
`persistence/sql` y composición por constructor.

**Resumen del cambio 1.3.0:** Se establece que cada servicio implementa su
interfaz específica y que la reutilización entre servicios debe resolverse por
composición, sin herencia de una clase base genérica.

**Resumen del cambio 1.2.0:** Se fija la regla de usar una sola
`application.properties` para este proyecto y evitar perfiles separados salvo
aprobación explícita del equipo.

**Resumen del cambio 1.1.0:** Se incorpora Spring Security como dependencia
obligatoria para autenticación y autorización dentro del paquete `security`.

**Resumen del cambio 2.3.0:** Se establecen controles transaccionales y de
concurrencia para saldos, tokens y órdenes; auditoría financiera append-only e
inmutable; y aislamiento del motor de emparejamiento en la capa de servicios.
También se hacen obligatorias las pruebas de rollback y concurrencia para los
servicios financieros y de mercado.

## Propósito

Este documento define los principios innegociables que gobiernan el diseño e
implementación del sistema. Toda spec, plan o tarea generada por speckit MUST
cumplir estas reglas. Ante cualquier conflicto entre una spec/plan y esta
constitution, prevalece la constitution.

---

## Stack tecnológico

- **Backend:** Java 21, Spring Boot, Spring Security, PostgreSQL y Playwright for Java
  dentro del módulo de scraping gobernado por el Principio XIII.
- **Testing backend aprobado:** JUnit 5, Mockito, Spring Boot test starters y
  ArchUnit (`com.tngtech.archunit:archunit-junit5`) para las reglas ejecutables
  de arquitectura.
- **Observabilidad backend aprobada:** `org.springframework.boot:spring-boot-starter-actuator`
  e `io.micrometer:micrometer-registry-prometheus`, ambas declaradas sin versión
  explícita y gestionadas por el plugin de Spring Boot.
- **Auditoría de web services aprobada:**
  `org.springframework.boot:spring-boot-starter-aspectj` (starter de AOP en
  Spring Boot 4), declarado sin versión explícita y gestionado por el plugin de
  Spring Boot. Su uso MUST limitarse a la auditoría de web services del paquete
  `auditoria`.
- **Caché backend aprobada:** `org.springframework.boot:spring-boot-starter-cache`
  y `com.github.ben-manes.caffeine:caffeine`, ambas declaradas sin versión
  explícita y gestionadas por el plugin de Spring Boot. Caffeine es la única
  implementación de caché aprobada; su uso MUST respetar el requisito no
  funcional "Caché".
- **Frontend:** React 19, Vite, TypeScript, Tailwind CSS 4, react-router-dom 7.
  - Manejador de paquetes: Yarn (`.yarnrc.yml` en `/frontend`).
  - Estilos: Tailwind CSS 4 integrado vía plugin de Vite (`@tailwindcss/vite`). Los estilos específicos de componente se extraen en archivos `.styles.ts` con clases Tailwind.
- Comunicación Frontend–Backend vía HTTP/REST. El cliente HTTP del frontend es `src/lib/fetchClient.ts`, que lee la URL base de `VITE_API_URL` (fallback `http://localhost:8080`).

Cualquier desviación de este stack (agregar una librería estructural, un motor
de persistencia alternativo, un framework de frontend distinto, etc.) MUST
consultarse con el equipo antes de aplicarse.

---

## Principio I — Arquitectura en capas estricta

El backend MUST organizarse en los siguientes paquetes, sin mezclar
responsabilidades entre ellos:

- `model`: entidades de dominio, con anotaciones (`@Entity`, `@Data`,
  `@Builder`, etc.) y la lógica de negocio e invariantes del dominio.
- `controller`: controladores REST. Contiene el subpaquete `dto` con los DTOs
  de request/response.
- `service`: lógica de orquestación de negocio, dividida en `interfaces` (los
  contratos) e `impl` (las implementaciones). Las excepciones específicas de
  servicios deben vivir exclusivamente en `exceptions`, según el Principio V.
- `persistence`: acceso a datos. El subpaquete `repository` se divide en
  `interfaces` e `impl`. El subpaquete `sql` contiene los DAOs Spring Data JPA.
- `adapter`: única ubicación de integraciones backend con sistemas externos,
  incluidas APIs HTTP y scraping. Cada fuente MUST tener su subpaquete
  `adapter/<fuente>/` con una estructura consistente de `dto/`, configuración,
  excepción, puerto e implementación. Es obligatorio reutilizar esta ubicación;
  queda prohibido crear `client/`, `gateway/` u otra carpeta paralela para la
  misma responsabilidad.
- `scheduler`: jobs programados (ej. `FootballDataScheduler`). Contiene únicamente
  beans `@Component` con métodos `@Scheduled`; la lógica de negocio de sincronización
  reside en `service`.
- `configuration`: configuración global de la aplicación (`SecurityConfig`,
  `RestClientConfig`, `ConfiguracionOpenApi`, `SchedulingConfig`, etc.).
- `security`: componentes de seguridad HTTP/JWT (`jwt/impl`, `handlers` como
  `JwtAuthenticationEntryPoint` y `JwtAccessDeniedHandler`, filtro `JwtAuthFilter`).
- `exceptions`: excepciones personalizadas de dominio y manejo centralizado de
  errores (`ControladorErrores`).
- `auditoria`: contiene únicamente el aspecto de auditoría de web services, el
  filtro de Correlation ID y las clases auxiliares que estos necesiten. Es un
  registro técnico de invocaciones y MUST NOT usarse como reemplazo de la
  auditoría financiera inmutable del Principio XVI.

La matriz de dependencias permitidas MUST ser:

```text
Controller ─┐
Scheduler  ─┼─► Service ─┬─► Persistence ─► Model
Security   ─┘            └─► Adapter

Auditoria ─► Model, exceptions   (sin dependencias entrantes; se activa por
                                  Spring AOP y el registro de filtros servlet)
```

- `Controller`, `Scheduler` y `Configuration` MUST NOT ser accedidas por ninguna
  otra capa.
- `Auditoria` MUST NOT ser accedida por ninguna otra capa, incluida
  `configuration`. Sus componentes se activan solo vía Spring AOP y el registro
  de filtros servlet.
- `Auditoria` MUST NOT depender de `controller`, `service`, `persistence`,
  `adapter`, `scheduler`, `security` ni `configuration`. Puede usar `model`,
  `exceptions`, Spring, SLF4J, Logback, Jackson y Jakarta.
- El punto de corte de la auditoría MUST definirse por la anotación
  `@RestController`, sin importar clases concretas de `controller`.
- `Service` solo puede ser accedido por `Controller`, `Scheduler`, `Security`
  y `Configuration`.
- `Persistence` solo puede ser accedido por `Service` y `Configuration`.
- `Adapter` solo puede ser accedido por `Service` y `Configuration`.
- `Security` solo puede ser accedido por `Configuration`.
- `Configuration` puede depender de cualquier capa salvo `auditoria` para
  cablear la aplicación, y ninguna otra capa puede depender de `configuration`.
- `Model` y `exceptions` son transversales: cualquier capa puede usarlos.
- `Model` MUST NOT depender de `controller`, `service`, `persistence`, `adapter`,
  `scheduler`, `security` ni `configuration`.
- Fuera de `service` ninguna clase puede depender de `service/impl`; las demás
  capas deben depender de `service/interfaces`.
- Los DAOs de `persistence/sql` solo pueden ser usados desde `persistence`;
  los services acceden a datos mediante repositorios declarados por el Principio IV.
- Las entidades anotadas con `@Entity` viven solo en `model`.
- Las interfaces de Spring Data (`Repository` y derivadas) viven solo en
  `persistence/sql`.
- Las clases anotadas con `@RestController` viven en `controller` y sus nombres
  terminan en `Controller`. Las clases `@RestControllerAdvice`, como
  `ControladorErrores`, viven en `exceptions`.
- No puede haber ciclos de dependencia entre los paquetes de primer nivel
  `unq.losrecursionistas.backend.(*)..`.
- Estas reglas se verifican automaticamente con
  `backend/src/test/java/unq/losrecursionistas/backend/architecture/ArquitecturaCapasTest.java`.
  Las reglas de `auditoria` MUST incorporarse a ese test en el mismo PR que
  implemente la feature, según Governance.

---

## Principio II — El modelo es dueño de la lógica de negocio

- Los modelos MUST llevar las anotaciones necesarias para que Spring
  Boot/JPA funcionen correctamente (`@Entity`, `@Table`, `@Data`, `@Builder`,
  `@NoArgsConstructor`/`@AllArgsConstructor`, relaciones, etc.).
- Las reglas y cálculos propios del dominio (por ejemplo, actualización de
  posición del portfolio, cálculo de ganancia/pérdida, invariantes de tokens)
  MUST vivir en los objetos de modelo, no en los servicios.
- El modelo MUST proteger sus invariantes y lanzar sus propias excepciones de
  dominio cuando una regla se incumpla (ver Principio V).

---

## Principio III — Contrato de los servicios de dominio

- Los servicios MUST retornar únicamente entidades de dominio, DTOs de autenticación/casos de uso o `Page<Entidad>`. **Prohibido** contener lógica de presentación o detalles del protocolo HTTP.
- El mapeo a DTO de respuesta HTTP es responsabilidad del `controller` (excepto flujos de autenticación donde `AuthService` expone el resultado de autenticación).
- Los servicios se definen mediante interfaz (`service/interfaces`) y su implementación (`service/impl`).
- Cada implementación de servicio MUST implementar su propia interfaz de caso de uso (ej: `AuthService` / `AuthServiceImpl`). Las implementaciones MUST NOT extender una clase base genérica de servicios únicamente para reutilizar operaciones comunes; esa reutilización MUST resolverse por composición cuando sea necesaria.
- La configuración principal de Spring Security MUST llamarse `SecurityConfig` (o equivalente del contexto) y residir en `configuration`. Prohibido crear nombres redundantes u obsoletos (ej: `ManejadorToken`, `PoliticaAcceso`).
- Los adaptadores de infraestructura e identidad que implementen contratos de Spring Security (por ejemplo, `UserDetailsService`) MUST ubicarse en `service/impl` y su interfaz en `service/interfaces`.
- Las implementaciones JWT de firma de tokens y el filtro HTTP `JwtAuthFilter`
  viven en `security/jwt/impl`. La interfaz `JwtService` vive en
  `service/interfaces`; por ejemplo, `JwtServiceImpl` en `security/jwt/impl`
  implementa el contrato `JwtService`. Los manejadores de excepciones 401/403
  (`JwtAuthenticationEntryPoint`, `JwtAccessDeniedHandler`) viven en
  `security/handlers`. Esta ubicación es compatible con la dependencia
  `security -> service` permitida por el Principio I.
- El dominio y la aplicación MUST depender solo de puertos (interfaces) y
  nunca de adaptadores concretos, clientes HTTP ni Playwright.

---

## Principio IV — Paginación obligatoria

- Toda consulta que devuelva múltiples registros (listados, búsquedas,
  filtros) MUST retornar `Page<T>`. **Prohibido** retornar `List<T>`, salvo
  catálogos fijos o enumeraciones acotadas por diseño (ej. lista de ligas
  soportadas).
- El **Service** MUST construir el `Pageable` al inicio del método con
  `PageRequest.of(page, tamano)` y pasarlo al Repository. El tamaño de página
  por defecto del MVP es **12**.
- El **Controller** MUST recibir `page` con valor por defecto 0, invocar al
  Service y mapear el resultado con `Page.map(...)` cuando deba convertir
  entidades a DTOs.
- El **Repository** MUST propagar el `Page<T>` desde el DAO/JPA, sin
  materializar listas ni paginar en memoria.
- Cada repositorio de dominio MUST declarar su contrato en
  `persistence/repository/interfaces` y su adaptador en
  `persistence/repository/impl`. El adaptador MUST recibir el DAO concreto por
  constructor y delegar el acceso a datos; no debe contener consultas JPQL ni
  administrar directamente un `EntityManager` cuando exista un DAO Spring
  Data bajo `persistence/sql`.

---

## Principio V — Manejo de errores

- Todas las excepciones personalizadas MUST ser no chequeadas (extender
  directa o indirectamente de `RuntimeException`) y vivir exclusivamente en
  `exceptions`. MUST NOT existir excepciones personalizadas bajo
  `service/impl/exceptions` u otro paquete distinto de `exceptions`.
- El manejo centralizado de errores (`@ControllerAdvice` o equivalente) MUST
  vivir también en `exceptions`, traduciendo excepciones de dominio a
  respuestas HTTP adecuadas.

---

## Principio VI — Validación por capas

Cada capa valida únicamente lo que puede conocer y controlar. **Prohibido**
mezclar concerns de transporte, orquestación y reglas de negocio:

- **DTO de request:** MUST validar forma y tipos del request, incluyendo
  trimming, longitud mínima/máxima, regex de emails y cadenas no vacías (ej. `@NotBlank`, `@NotNull`, `@Positive`, `@Size`, `@Email`). Esa responsabilidad de saneamiento y formato corresponde exclusivamente a los DTOs de entrada (`dtoRequest`) y a la capa de controladores (`controller`).
- **Service:** MUST validar la existencia de lo solicitado y la viabilidad de
  la acción; los IDs MUST resolver entidades existentes antes de continuar
  (fail-fast antes de tocar el dominio).
- **Model:** MUST proteger los invariantes del dominio y lanzar excepciones
  propias cuando una regla de negocio se incumpla (ej. saldo insuficiente,
  tokens insuficientes). **Prohibido** agregar o probar validaciones de formato de texto en el modelo.

---

## Principio VII — Testing obligatorio

- Como regla general vigente, la suite de pruebas unitarias funcionales MUST
  estar acotada estrictamente a la jerarquía de paquetes `model` y `service`.
- Se admite un único test de reglas de arquitectura con ArchUnit:
  `architecture/ArquitecturaCapasTest`. Este test es la verificación ejecutable
  obligatoria de los Principios I, III, IV y V, forma parte de la suite por
  defecto y MUST ejecutarse con `./gradlew test`.
- Se admite, como excepción adicional, un test de integración
  `observabilidad/ObservabilidadSeguridadTest` basado en MockMvc. Este test MUST
  verificar que `/actuator/health` es público y no muestra detalles de
  componentes; que `info`, `metrics` y `prometheus` responden 401 sin token,
  403 con `ROLE_USUARIO` y 200 con `ROLE_ADMIN`; y que un endpoint no aprobado
  (por ejemplo `env`) responde 404. Justificación: la exposición de Actuator es
  un riesgo de seguridad que no puede verificarse con tests de `model` ni
  `service`. Esta excepción MUST NOT interpretarse como habilitación de otros
  tests de `configuration` o `security`.
- Se admite, como excepción acotada, el test unitario
  `auditoria/AuditoriaWebServiceAspectoTest`, sin contexto Spring. Este test
  MUST verificar: los campos registrados; el enmascarado de contraseñas (el
  valor real no aparece en el log); la omisión de `UserDetails`; el usuario
  `anonimo`; y que, ante una excepción del endpoint, se registra `ERROR` y se
  propaga la misma excepción. Esta excepción MUST NOT interpretarse como
  habilitación de otros tests de infraestructura.
- Se admite, como excepción acotada, el test `service/RankingCacheTest` con un
  contexto Spring mínimo: `@SpringJUnitConfig` que cargue solo la
  configuración de caché y los servicios involucrados, con sus dependencias
  mockeadas. MUST NOT usar `@SpringBootTest`. Este test MUST verificar que una
  consulta repetida del ranking no vuelve a consultar el repositorio, y que la
  caché se invalida tras un recálculo de cotizaciones y tras un cambio de
  estrategia activa. Justificación: el comportamiento de `@Cacheable` y
  `@CacheEvict` depende del proxy de Spring y no puede verificarse con tests
  unitarios de Mockito puros. Esta excepción MUST NOT interpretarse como
  habilitación de otros tests de infraestructura.
- **Alcance en `model`:** Mantener únicamente tests unitarios simples para métodos de negocio específicos que pertenezcan intrínsecamente al dominio/entidad (ej. cálculo de totales, cambio de estados, lógica pura de negocio). Si una clase de modelo solo contiene atributos, getters, setters y constructores generados por Lombok (`@Data`, `@Getter`, `@Setter`, `@Builder`), **NO debe tener archivo de test individual**.
- **Remoción de tests redundantes:** **Prohibido** probar en la capa de modelo validaciones de formato de cadenas o campos de texto. **Prohibido** incluir tests redundantes, boilerplate, de contexto básico de Spring Boot, documentación de configuración o infraestructura de seguridad genérica (ej: `BackendApplicationTests`, `ValidacionInfraestructuraTest`, o clases de prueba genéricas dentro de `configuration` o `security`). Esta prohibición se aplica a tests de arquitectura genéricos o boilerplate; no incluye las reglas específicas y verificables de `ArquitecturaCapasTest`.
- Los tests de la capa `service` MUST testear únicamente métodos y servicios reales que estén implementados en la aplicación. El alcance actual incluye: `AuthServiceTest`, `EquipoServiceTest`, `JugadorServiceTest`, `LigaServiceTest`, `SincronizacionServiceTest`, `UsuarioDetailsServiceTest` y `UsuarioServiceTest`. Los adaptadores de identidad (`UsuarioDetailsServiceImpl`) también son testeables dentro de `service`.
- El alcance de tests de la capa `service` MUST incluir también `CotizacionServiceTest`,
  `EstrategiaAdminServiceTest` y un test unitario por cada implementación concreta
  de `EstrategiaCotizacion`. `EstrategiaAdminServiceTest` MUST cubrir: consulta de
  estrategia activa con y sin registro persistido, cambio efectivo con auditoría,
  idempotencia (misma estrategia ya activa), rechazo por recálculo en curso,
  rechazo por rol insuficiente y rollback ante fallo de persistencia.
- El adapter de scraping MUST probarse con tests unitarios basados en fixtures
  HTML/JSON locales, sin acceder a WhoScored durante CI. Los tests de integración
  que levanten Playwright o accedan a la web real MUST quedar marcados aparte y
  ser opcionales, nunca un requisito de la suite por defecto.
- Cada método expuesto en los servicios y modelos MUST contar con:
  - **Camino feliz (Happy path):** verificación del funcionamiento correcto con datos válidos.
  - **Casos de borde y excepciones (Edge cases):** búsqueda de recursos inexistentes, credenciales inválidas, duplicaciones, saldos/tokens insuficientes y excepciones del dominio.
- **Estilo conciso y directo:** usar bloques `@BeforeEach` para instanciar fixture de pruebas, Mocks simples (`@ExtendWith(MockitoExtension.class)`) para tests unitarios y nombres de métodos de prueba descriptivos en español sin caracteres no ASCII (ej. `testLoginConCredencialesInvalidasLanzaExcepcion`).
- Todo servicio financiero o de mercado MUST contar además con pruebas
  unitarias aisladas que verifiquen rollback ante excepciones, rechazo por
  fondos o tokens insuficientes y simulación de condiciones de carrera o
  concurrencia. Estas pruebas MUST demostrar que no quedan saldos negativos,
  doble gasto ni reservas parciales después de un fallo.

---

## Principio VIII — Integración con APIs externas

- El sistema integra actualmente Football-Data.org (API oficial v4) como fuente
  externa de datos de jugadores, equipos y ligas. Su integración MUST residir
  bajo `adapter/footballdata/`. WhoScored queda reservado exclusivamente para
  estadísticas de jugadores mediante `adapter/whoscored/`.
- Cada fuente externa MUST tener su propio subpaquete `adapter/<fuente>/` con
  `dto/`, configuración propia, excepción propia, puerto e implementación.
  Los DTOs MUST permanecer dentro de `adapter/<fuente>/dto/` y no filtrarse al
  dominio; el mapeo MUST ocurrir en la frontera del adaptador.
- El dominio y la aplicación MUST invocar únicamente puertos. Está prohibido
  invocar directamente implementaciones concretas, clientes HTTP o Playwright
  desde `model`, `service`, `controller` o `scheduler`.
- Cada integración MUST encapsular los errores de su librería externa en una
  excepción propia, conservando la causa original; ninguna excepción de la
  librería externa puede propagarse fuera del adaptador.
- **Antes de agregar** una nueva fuente externa o modificar los endpoints/credenciales/estrategia de sincronización de las existentes, speckit MUST preguntar y proponer alternativas antes de codificar. Este paso es bloqueante: no se avanza sin confirmación.

---

## Principio XIII — Scraping hexagonal con Playwright

El scraping de estadísticas de jugadores desde WhoScored MUST ser un módulo
reemplazable y aislado. La aplicación MUST depender únicamente de `ScrapingPort`;
`ScrapingRestAdapter` MUST ser sustituible por otra implementación (por ejemplo,
una API oficial) sin modificar el dominio ni los casos de uso. Playwright MUST
ser conocido únicamente por `ScrapingRestAdapter` y `ScrapingConfiguration`.
Ninguna entidad, servicio de dominio, repositorio, controller o scheduler MUST
importar Playwright.

La estructura de paquetes y nombres es obligatoria y exacta dentro de
`adapter/whoscored/`: `dto/` para DTOs de estadísticas sin lógica;
`ScrapingConfiguration.java` para beans de Playwright/Browser, propiedades,
timeouts y ciclo de vida; `ScrapingException.java` para los errores propios;
`ScrapingPort.java` para el contrato; y `ScrapingRestAdapter.java` para la
implementación con Playwright. No se MUST agregar otra capa o paquete al módulo
sin una enmienda a esta constitution que justifique la necesidad. La
configuración global existente en `configuration/` permanece separada.

Todas las excepciones de Playwright, navegación, parsing, timeout, red o
anti-bot MUST envolverse en `ScrapingException`, conservando la causa original y
un mensaje operativo claro; ninguna excepción de Playwright MUST escapar del
adapter. Playwright, Browser y BrowserContext MUST crearse y cerrarse de forma
controlada mediante beans con destrucción explícita o `try-with-resources` por
página/contexto, sin fugas de procesos Chromium.

Los timeouts, modo headless, user-agent, demoras, límites de rate limiting y
reintentos MUST externalizarse en `application.yml`; no se permiten valores
hardcodeados para esos controles. El adapter MUST aplicar rate limiting entre
requests, reintentos acotados con backoff y concurrencia conservadora. La
documentación de la feature MUST advertir que la protección anti-bot y los
términos de WhoScored pueden restringir el scraping, y el adapter MUST fallar
de forma controlada ante ese riesgo.

La extracción MUST priorizar datos estructurados (JSON embebido o respuestas de
red interceptadas) sobre selectores CSS frágiles. Los selectores y claves MUST
centralizarse en un único punto del adapter. Los DTOs MUST ser inmutables
(`record` cuando Java 21 lo permita), contener solo datos validados y permanecer
separados de las entidades de persistencia. El mapeo DTO-dominio MUST vivir
fuera del adapter.

Las URLs MUST aceptar slugs codificados, incluidos caracteres especiales como
`%C3%A9`, y el `playerId` numérico de WhoScored MUST ser el identificador
primario para el matching con `Jugador.idExterno`. Solo cuando no exista ese
identificador se permite fallback por nombre normalizado sin acentos junto con
fecha de nacimiento o equipo. Si no hay match o existe ambigüedad, el sistema
MUST registrar el motivo y MUST abstenerse de persistir estadísticas dudosas.

Cada scraping MUST registrar de forma estructurada la URL, duración y resultado,
sin incluir credenciales ni datos sensibles. Los tests MUST verificar happy path,
timeouts, HTML/JSON inválido, retry y errores envueltos usando fixtures locales;
el CI MUST permanecer independiente de la web real.

---

## Principio XIV — Sistema de cotización con estrategia intercambiable

El sistema de cotización MUST implementarse como un módulo aislado que no conoce
los detalles del scraping ni de la ingesta. La lógica de cada estrategia de
cotización MUST vivir en implementaciones intercambiables del contrato
`EstrategiaCotizacion`, cuya interfaz residirá en `service/interfaces`. Las
implementaciones concretas MUST ubicarse en `service/impl/estrategia/`.
Queda prohibido ubicar lógica de cálculo de cotización en `model`, `controller`
o `adapter`.

### Resolución de la estrategia activa (dos niveles)

La estrategia activa MUST resolverse en tiempo de ejecución según la siguiente
prioridad, en este orden:

1. **Fuente primaria — base de datos:** si existe una estrategia persistida por
   un administrador mediante el panel, esa estrategia es la activa. MUST
   sobrevivir al reinicio del sistema.
2. **Fuente de respaldo — configuración:** si no existe ninguna estrategia
   persistida en la base de datos, se utiliza el valor de
   `cotizacion.estrategia.activa` en `application.yml` como valor inicial.
   Esta propiedad MUST mantenerse como respaldo obligatorio.

`CotizacionService` MUST resolver la estrategia activa en cada ejecución de
recálculo leyéndola desde el repositorio en tiempo de ejecución; queda prohibido
inyectarla como campo fijo en tiempo de arranque. Las estrategias disponibles
MUST inyectarse como mapa de beans (`Map<String, EstrategiaCotizacion>`); quedan
prohibidos los condicionales hardcodeados para seleccionar estrategias.

El cambio de estrategia activa desde el panel administrativo MUST persistirse
en la base de datos dentro de una transacción atómica y conservarse después
de reiniciar el sistema. Este cambio MUST rechazarse si existe un recálculo
en curso al momento de la solicitud, dejando intacta la estrategia activa.

Cada `Cotizacion` persistida MUST registrar el nombre de la estrategia usada
para calcularla. Este campo MUST ser inmutable una vez persistido.

El scheduler de cotización MUST llamarse `CotizacionScheduler`, ubicarse en
`scheduler/` y configurarse mediante `scheduler.cotizacion.cron` en
`application.yml`. Su ventana de ejecución MUST ser posterior a la ventana de
`WhoScoredScheduler`.

Los pesos de cada estrategia y los parámetros `valorBase`, `factorEscala` y
`ventana-dias` MUST externalizarse en `application.yml`; no se permiten valores
hardcodeados para esos parámetros.

### Ranking de jugadores

El ranking expuesto por `GET /players/ranking` MUST construirse con la
cotización vigente de cada jugador, que es la misma que usa el mercado para
operar. MUST incluir solo a los jugadores cuya cotización vigente fue calculada
con la estrategia activa.

Cambiar la estrategia activa no dispara un recálculo de cotizaciones. Hasta el
siguiente recálculo, el ranking puede quedar vacío; este resultado es válido y
MUST NOT tratarse como error.

---

## Principio XV — Consistencia transaccional e integridad financiera

- Toda operación que modifique saldos de crédito, tenencia de tokens o reserve
  recursos en órdenes activas MUST ejecutarse dentro de una transacción atómica
  (`@Transactional`) con un nivel de aislamiento que prevenga lecturas sucias y
  no repetibles.
- El sistema MUST aplicar control de concurrencia pesimista u optimista a nivel
  de base de datos sobre los registros de saldo del usuario y las tenencias de
  tokens antes de admitir o emparejar una orden. Bajo ninguna condición se
  permite doble gasto ni saldo negativo.
- La transacción MUST revertir todas las modificaciones parciales cuando una
  validación, reserva, emparejamiento o persistencia falle.

Esta consistencia es un requisito crítico e innegociable: cualquier fallo de
concurrencia puede corromper la integridad financiera del sistema.

---

## Principio XVI — Inmutabilidad y auditoría transaccional

- Toda transacción ejecutada en el mercado, incluyendo intercambios de tokens y
  créditos, MUST generar un registro de auditoría append-only e inmutable en la
  base de datos.
- El sistema MUST NOT actualizar ni eliminar registros históricos de
  transacciones financieras o auditorías.
- Cada registro de auditoría MUST almacenar el identificador de la entidad
  afectada, el autor de la operación, una marca temporal exacta con zona
  horaria, el detalle del cambio y los estados anterior y posterior.
- Los mecanismos de persistencia y autorización MUST impedir modificaciones o
  eliminaciones de registros históricos después de su creación.

La inmutabilidad garantiza trazabilidad regulatoria y permite auditar y
reproducir la evolución del historial financiero y del portfolio.

---

## Principio XVII — Aislamiento del motor de emparejamiento

- La lógica de emparejamiento de órdenes MUST orquestarse íntegramente en la
  capa `service/` mediante puertos e interfaces bien definidos; la validación
  de invariantes MUST delegarse al modelo `model/`.
- El motor MUST ser agnóstico del protocolo de entrada y poder dispararse tanto
  por solicitudes HTTP sincrónicas como por procesos asíncronos o schedulers.
- El motor MUST NOT acoplarse a sesiones web, DTOs de transporte ni detalles de
  infraestructura. Los adaptadores de entrada solo deben traducir la entrada
  al puerto del caso de uso.

Este aislamiento respeta la arquitectura hexagonal y permite probar
unitariamente el libro de órdenes sin dependencias de infraestructura.

---

## Principio IX — Consultar ante ambigüedad arquitectónica

Ante cualquier duda de diseño o implementación no resuelta explícitamente por
esta constitution (por ejemplo: estrategia de autenticación, versionado de
estrategias de cotización, modelado de la tabla de auditoría, elección entre
`@ManyToOne` vs. relación desnormalizada, etc.), speckit MUST detenerse y
presentar al equipo al menos dos alternativas viables con sus tradeoffs antes
de generar código o artefactos. No se asume una decisión por default.

---

## Principio X — Idioma del proyecto

- Toda la documentación generada por speckit MUST estar redactada en español
  técnico, coherente y consistente, incluyendo constitution, specs, planes,
  tareas, checklists, decisiones, criterios de aceptación y reportes.
- Todo el código nuevo MUST utilizar nombres en español cuando el dominio lo
  requiera, incluyendo clases, métodos, variables, DTOs, excepciones, tests y
  mensajes funcionales.
- Los identificadores de código MUST usar únicamente caracteres ASCII. En
  particular, está prohibido utilizar la letra `ñ` o `Ñ` en nombres de
  paquetes, clases, métodos, variables, propiedades, endpoints, archivos de
  código y nombres de tests. Cuando una palabra española contenga `ñ`, debe
  emplearse una forma ASCII equivalente, por ejemplo `contrasena`.
- Los nombres propios de tecnologías, proveedores, estándares y APIs pueden
  conservar su denominación oficial, por ejemplo WhoScored, Football-Data.org,
  Spring Boot, REST y OpenAPI.
- Los comentarios, documentación y mensajes de código también MUST estar en
  español, salvo nombres oficiales o contenido técnico que deba conservarse
  literalmente.

---

## Principio XI — Desarrollo estrictamente acotado (No Over-Engineering / YAGNI)

- **Desarrollo estrictamente acotado (No Over-Engineering / YAGNI):**
  Queda estrictamente prohibido crear clases, modelos, DTOs, métodos, servicios, configuraciones o tests para funcionalidades que no se hayan solicitado explícitamente en el pedido actual. No agregues código "por si acaso" ni implementes cosas de forma anticipada. Enfócate única y exclusivamente en resolver lo que se pide en el prompt puntual, manteniendo el código lo más simple y directo posible.

---

## Principio XII — Arquitectura del frontend

El frontend MUST respetar la estructura existente bajo `src/`, sus convenciones
y las especificaciones funcionales y técnicas definidas en `specs/`. Toda
funcionalidad visual MUST implementarse mediante componentes correctamente
componentizados, cohesivos y reutilizables, evitando componentes monolíticos y
cambios estructurales innecesarios.

- `app/`: punto de entrada de la aplicación. Contiene `main.tsx`, `App.tsx`, `router.tsx` (definición de rutas con react-router-dom) y `providers.tsx` (wrapping de proveedores globales como `BrowserRouter`).
- `features/`: módulos de dominio de UI. Cada feature (ej. `auth`, `jugadores`) es un directorio autocontenido con `api/`, `components/`, `hooks/` y `types.ts`. Los módulos MUST exportar su API pública a través de `index.ts`.
- `components/`: componentes compartidos entre features (ej. `Header`, `Footer`, `Layout`). Cada componente MUST tener su propio directorio con `ComponentName.tsx`, `ComponentName.styles.ts` e `index.ts`.
- `pages/`: componentes de página, montados directamente en el router. Las páginas orquestan componentes de `features/` y `components/` pero no contienen lógica de negocio propia.
- `lib/`: utilitarios transversales (ej. `fetchClient.ts`).

**Reglas:**
- Los componentes MUST tener una única responsabilidad clara, interfaces
  tipadas y composición preferida sobre duplicación o acoplamiento innecesario.
- Las nuevas implementaciones MUST reutilizar componentes, patrones,
  tecnologías y estilos existentes antes de crear alternativas.
- Todo cambio MUST preservar la consistencia visual, la accesibilidad y el
  tipado seguro del frontend.
- Los estilos MUST definirse en archivos `.styles.ts` como objetos con clases Tailwind, no en línea ni en archivos CSS separados por componente.
- El token JWT y el nombre de usuario autenticado MUST almacenarse en `localStorage` con las claves `token` y `nombreUsuario` respectivamente.
- Las páginas MUST usar el `Layout` compartido como wrapper de rutas en el router, no incluirlo individualmente.
- Las llamadas HTTP MUST realizarse a través de `fetchClient` (nunca `fetch` directo en componentes); los módulos de `api/` dentro de cada feature son los únicos que invocan a `fetchClient`.

---

## Requisitos no funcionales transversales

- **Configuración:** este proyecto MUST mantener una sola configuración base en
  `application.yml`, sin archivos `application-local.yml` ni
  perfiles separados a menos que el equipo apruebe explícitamente otra
  estrategia. La configuración local se documenta y mantiene en ese único
  archivo. El paquete `configuration/` MUST contener únicamente configuración
  global de la aplicación; la configuración propia de cada integración MUST
  vivir en `adapter/<fuente>/`.
- **Observabilidad:**
  - Los endpoints de monitoreo MUST exponerse únicamente mediante Spring Boot
    Actuator bajo `/actuator`, configurados en `application.yml`, sin perfiles
    nuevos.
  - Los únicos endpoints de Actuator expuestos por HTTP MUST ser `health`,
    `info`, `metrics` y `prometheus`. Cualquier otro endpoint de Actuator
    (`env`, `beans`, `configprops`, `heapdump`, `threaddump`, `loggers`,
    `mappings`, `shutdown`, etc.) MUST NOT exponerse sin una enmienda a esta
    constitution.
  - `/actuator/health` es el único endpoint de Actuator público y MUST NOT
    mostrar detalles de componentes a usuarios no autenticados. `info`,
    `metrics` y `prometheus` MUST requerir `ROLE_ADMIN`, declarado en
    `SecurityConfig` dentro de `configuration/`.
  - Las métricas MUST registrarse con Micrometer (no se admiten librerías de
    métricas alternativas) y exponerse en formato Prometheus en
    `/actuator/prometheus`.
  - Excepción acotada: se admiten endpoints REST administrativos de solo lectura
    bajo `/api/admin/observabilidad/**` para el panel de administración. Esos
    endpoints MUST:
    - requerir `ROLE_ADMIN` en `SecurityConfig`;
    - limitarse a resumir datos que ya publican Actuator o Micrometer, y
      agregados de datos de negocio persistidos;
    - MUST NOT incluir detalles de componentes de salud.

    Esta excepción MUST NOT usarse para exponer información que Actuator no
    publica, ni endpoints de monitoreo de propósito general.
  - Ningún endpoint de monitoreo ni métrica MUST exponer credenciales, tokens,
    secretos, valores de propiedades de configuración ni datos personales.
  - Correlation ID por request: un filtro servlet en `auditoria/`, de máxima
    precedencia (antes de la cadena de Spring Security), MUST reutilizar el
    header `X-Correlation-Id` entrante si tiene formato válido (solo
    alfanuméricos y guiones, con longitud acotada) o, en caso contrario,
    generar un UUID. Durante el request MUST guardarlo en el MDC con la clave
    `correlationId`, MUST devolverlo en el header `X-Correlation-Id` de la
    respuesta y MUST limpiar el MDC al terminar. El Correlation ID MUST aparecer
    en el log de auditoría y en el log general.
  - Se mantienen vigentes los requisitos de logs estructurados y métricas de
    latencia y tasa de error.
- **Auditoría:** registro inmutable de toda transacción financiera (autor,
  detalle del cambio, timestamp, estado anterior y posterior), según el
  Principio XVI.
- **Auditoría de web services:**
  - Toda invocación a un método de un `@RestController` MUST registrar:
    timestamp con zona `America/Argentina/Buenos_Aires`, usuario autenticado (o
    `anonimo`), operación (`Clase.metodo`, verbo HTTP y URI), parámetros,
    tiempo de ejecución en milisegundos, resultado (`EXITO`, o `ERROR` con el
    tipo de excepción) y Correlation ID.
  - El registro MUST hacerse con SLF4J sobre Logback, en el logger dedicado
    `AUDITORIA`, con un archivo propio (`auditoria.log`) con rotación diaria y
    separado del log general, en formato JSON de una línea por evento. MUST
    usarse el logging estructurado nativo de Spring Boot, sin librerías de
    logging adicionales.
  - Se admite `backend/src/main/resources/logback-spring.xml` como único
    archivo de configuración adicional a `application.yml`. Los valores
    ajustables (ruta, días de retención y largo máximo de parámetros) MUST
    externalizarse en `application.yml`.
  - Los parámetros sensibles MUST enmascararse como `***`: los campos
    `contrasena`, `password`, `token` y `secret`, a cualquier profundidad. Los
    objetos de infraestructura e identidad (`HttpServletRequest`,
    `HttpServletResponse`, `MultipartFile`, `Authentication`, `Principal`,
    `UserDetails`, parámetros `@AuthenticationPrincipal` y `BindingResult`)
    MUST omitirse. El valor de retorno de los endpoints MUST NOT registrarse.
  - Un fallo al registrar MUST NOT alterar la respuesta ni la excepción del
    endpoint.
  - Esta auditoría es un registro técnico de invocaciones y MUST NOT
    reemplazar la auditoría financiera inmutable del Principio XVI.
- **Caché:**
  - Se usa exclusivamente la abstracción de Spring Cache (`@Cacheable`,
    `@CacheEvict`) con Caffeine en memoria, por instancia. No se admite caché
    distribuida sin una enmienda a esta constitution.
  - `@EnableCaching` y la configuración del `CacheManager` MUST vivir en
    `configuration/`.
  - Las anotaciones de caché MUST ubicarse solo en métodos públicos de
    `service/impl`. MUST NOT usarse en `controller`, `persistence`, `model`,
    `adapter`, `scheduler` ni `auditoria`.
  - Los nombres de caché, el tamaño máximo, la expiración y el registro de
    estadísticas MUST externalizarse en `application.yml`.
  - Toda operación pública que modifique datos cacheados MUST invalidar la
    caché correspondiente, y la invalidación MUST hacerse efectiva después del
    commit de la transacción. La expiración es solo una red de seguridad y no
    reemplaza la invalidación.
  - Las estadísticas de caché (hits y misses) MUST publicarse vía Micrometer en
    `/actuator/prometheus`.
- **Seguridad:** validación estricta de inputs, manejo seguro de tokens de
  autenticación/autorización.
- **Calidad de código:** todo código Java del backend, TypeScript del frontend y
  sus tests MUST respetar las directrices de Clean Code y buenas prácticas
  definidas en `.agents/skills/sonarcloud-quality/SKILL.md`. Queda prohibido
  introducir nuevos code smells, vulnerabilidades o incumplimientos del Quality
  Gate del proyecto. Antes de entregar cambios, deben ejecutarse las
  verificaciones aplicables, incluyendo `./gradlew test` para backend o tests
  Java, lint/type-check/tests del frontend y el escaneo de SonarCloud
  disponible; toda verificación no ejecutada MUST informarse con su motivo.
- **Verificación de arquitectura:** `./gradlew test` incluye
  `ArquitecturaCapasTest` y cualquier otro test ejecutable de la suite por
  defecto. Un fallo de ArchUnit MUST bloquear la entrega hasta corregir la
  estructura o aprobar la enmienda correspondiente de esta constitution.
- **Documentación:** todos los endpoints MUST documentarse con OpenAPI
  (Swagger).
- **Scheduler:** sincronización periódica de datos desde Football-Data.org vía
  `FootballDataScheduler` (cron configurado en `application.yml` bajo
  `scheduler.football-data.cron`; actualmente domingos a medianoche zona Argentina).
  La habilitación del scheduler MUST configurarse en `SchedulingConfig`. La ingesta
  periódica de WhoScored MUST vivir bajo el paquete `scheduler`, mediante
  `WhoScoredScheduler`, y configurarse en `application.yml` bajo
  `scheduler.whoscored.cron`. `WhoScoredScheduler` MUST ejecutarse de forma
  desacoplada de la sesión HTTP y del `SecurityContext`, sin depender de un usuario
  autenticado. Su ventana de ejecución MUST garantizar que los datos base de
  Football-Data existan previamente antes de iniciar la ingesta de WhoScored.
- **Cotización:** el recálculo periódico de cotizaciones MUST vivir en `scheduler/`
  bajo `CotizacionScheduler`, con cron configurable bajo
  `scheduler.cotizacion.cron` y zona `America/Argentina/Buenos_Aires`. MUST
  ejecutarse sin sesión HTTP ni `SecurityContext`. Su ventana MUST ser posterior
  a la de `WhoScoredScheduler`.
- **Scraping:** toda operación de WhoScored MUST respetar el Principio XIII y
  sus propiedades externalizadas; no se permite activar scraping real en CI.

---

## Governance

- Esta constitution prevalece sobre cualquier spec, plan o tarea que la
  contradiga.
- Todo cambio en la estructura de capas o en las reglas de los Principios I,
  III, IV o V MUST reflejarse en `ArquitecturaCapasTest` dentro del mismo PR.
  Toda regla nueva en `ArquitecturaCapasTest` que cambie una restricción
  arquitectónica MUST tener respaldo previo o simultáneo en esta constitution;
  una regla nueva del test sin respaldo constituye una enmienda.
- `ArquitecturaCapasTest` MUST ampliarse para verificar también:
  - que `service` depende solo de puertos (`*Port` o interfaces) de `adapter`;
  - que ninguna clase fuera de `adapter` depende de
    `com.microsoft.playwright..`.
- Toda modificación a este documento MUST versionarse (semver), incluir un
  resumen del cambio y su motivo, y actualizar la fecha de última modificación.
  Una nueva sección o una expansión material de un principio incrementa MINOR;
  una redefinición incompatible o eliminación incrementa MAJOR; una aclaración
  no semántica incrementa PATCH.
- Toda enmienda MUST revisar la plantilla activa, preservar las reglas aún
  aplicables, registrar un Sync Impact Report temporal al inicio del documento
  y eliminar dicho comentario antes de crear el commit de la enmienda.
- Las enmiendas MUST ser revisadas por el equipo antes de aprobarse. La
  revisión de cumplimiento MUST comprobar la versión, las fechas ISO, la
  ausencia de placeholders sin justificar y la naturaleza declarativa y
  verificable de cada principio.
- Las specs y planes generados por speckit se revisan contra esta
  constitution antes de aprobarse; cualquier desviación MUST quedar
  explícitamente documentada y aprobada.
- Todo refactor estructural MUST verificarse compilando y ejecutando los tests
  antes y después del refactor. El commit del refactor estructural MUST estar
  separado del commit de cambios funcionales; si no existe un commit previo
  verificable, el cambio no cumple esta regla.
- Cada revisión de una feature de scraping MUST comprobar la estructura exacta
  de `adapter/<fuente>/`, la ausencia de dependencias concretas en dominio y
  aplicación, el cierre de recursos, la configuración externalizada, el
  matching por `playerId`, la política de errores y la cobertura con fixtures.
- Un cambio que agregue una fuente externa, altere la estrategia de matching,
  aumente la concurrencia o modifique los límites de scraping MUST documentar
  el impacto legal, operativo y de disponibilidad, y requerir aprobación antes
  de implementarse.
- Toda feature financiera o de mercado MUST demostrar en su revisión el uso de
  transacciones atómicas, control de concurrencia, auditoría append-only,
  aislamiento del motor de emparejamiento y la cobertura de rollback,
  insuficiencia de fondos/tokens y condiciones de carrera exigida por el
  Principio VII.
