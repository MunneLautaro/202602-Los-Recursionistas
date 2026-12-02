package unq.losrecursionistas.backend.service.impl;

import io.micrometer.core.instrument.FunctionCounter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.TimeGauge;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.distribution.CountAtBucket;
import io.micrometer.core.instrument.distribution.HistogramSnapshot;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.actuate.endpoint.CompositeHealthDescriptor;
import org.springframework.boot.health.actuate.endpoint.HealthDescriptor;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import unq.losrecursionistas.backend.model.ActividadDiariaCotizacion;
import unq.losrecursionistas.backend.model.ActividadDiariaMercado;
import unq.losrecursionistas.backend.service.interfaces.CotizacionService;
import unq.losrecursionistas.backend.service.interfaces.EstrategiaAdminService;
import unq.losrecursionistas.backend.service.interfaces.MetricasNegocio;
import unq.losrecursionistas.backend.service.interfaces.ObservabilidadService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.ToLongFunction;

@Service
public class ObservabilidadServiceImpl implements ObservabilidadService {
    private static final ZoneId ZONA_ARGENTINA = ZoneId.of("America/Argentina/Buenos_Aires");
    private static final int MAXIMO_ENDPOINTS = 10;
    private static final List<String> PREFIJOS_EXCLUIDOS = List.of("/actuator", "/api/admin/observabilidad");
    private static final String TAG_AREA = "area";
    private static final String HEAP = "heap";
    private static final String TAG_CACHE = "cache";
    private static final String HTTP_SERVER_REQUESTS = "http.server.requests";
    private static final String METODO_GET = "GET";
    private static final String URI_RANKING = "/players/ranking";
    private static final double UN_SEGUNDO_MS = 1000;
    private static final double CUANTIL_P50 = 0.50;
    private static final double CUANTIL_P95 = 0.95;
    private static final double CUANTIL_P99 = 0.99;

    private final MetricasNegocio metricas;
    private final EstrategiaAdminService estrategias;
    private final RepositoriosObservabilidad repositorios;
    private final MeterRegistry registro;
    private final ObjectProvider<HealthEndpoint> salud;
    private final long objetivoP95RankingMs;
    private final Clock clock;

    @Autowired
    public ObservabilidadServiceImpl(MetricasNegocio metricas, EstrategiaAdminService estrategias,
                                     RepositoriosObservabilidad repositorios, MeterRegistry registro,
                                     ObjectProvider<HealthEndpoint> salud,
                                     @Value("${observabilidad.sla.ranking.objetivo-p95-ms}") long objetivoP95RankingMs) {
        this(metricas, estrategias, repositorios, registro, salud, objetivoP95RankingMs,
                Clock.system(ZONA_ARGENTINA));
    }

    public ObservabilidadServiceImpl(MetricasNegocio metricas, EstrategiaAdminService estrategias,
                                     RepositoriosObservabilidad repositorios, MeterRegistry registro,
                                     ObjectProvider<HealthEndpoint> salud, long objetivoP95RankingMs, Clock clock) {
        this.metricas = metricas;
        this.estrategias = estrategias;
        this.repositorios = repositorios;
        this.registro = registro;
        this.salud = salud;
        this.objetivoP95RankingMs = objetivoP95RankingMs;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public ResumenNegocio resumenNegocio(int dias) {
        LocalDate hasta = LocalDate.now(clock);
        LocalDate desde = hasta.minusDays(dias - 1L);
        List<ActividadDiariaMercado> serieMercado = serieMercado(desde, hasta);
        List<ActividadDiariaCotizacion> serieCotizacion = serieCotizacion(desde, hasta);
        TotalesPeriodo totales = new TotalesPeriodo(
                serieMercado.stream().mapToLong(ActividadDiariaMercado::ordenesCompra).sum(),
                serieMercado.stream().mapToLong(ActividadDiariaMercado::ordenesVenta).sum(),
                serieMercado.stream().mapToLong(ActividadDiariaMercado::emparejamientos).sum(),
                serieMercado.stream().map(ActividadDiariaMercado::volumenCreditos)
                        .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP),
                serieCotizacion.stream().mapToLong(ActividadDiariaCotizacion::jugadoresCotizados).sum(),
                variacionPonderada(serieCotizacion));
        return new ResumenNegocio(dias, desde, hasta, metricas.consultarEnVivo(),
                new Actual(tokensEnCirculacion(), estrategiaActiva()), totales, serieMercado, serieCotizacion);
    }

    @Override
    public ResumenTecnico resumenTecnico() {
        return new ResumenTecnico(OffsetDateTime.now(clock), resumenSalud(), resumenRequests(),
                new Jvm(sumarGauges("jvm.memory.used", TAG_AREA, HEAP),
                        sumarGauges("jvm.memory.max", TAG_AREA, HEAP),
                        sumarGauges("jvm.threads.live", null, null),
                        sumarGauges("process.cpu.usage", null, null),
                        sumarGauges("system.cpu.usage", null, null),
                        uptimeSegundos()),
                new PoolConexiones(sumarGauges("hikaricp.connections.active", null, null),
                        sumarGauges("hikaricp.connections.idle", null, null),
                        sumarGauges("hikaricp.connections.pending", null, null),
                        sumarGauges("hikaricp.connections.max", null, null)));
    }

    @Override
    public ResumenRendimiento resumenRendimiento() {
        Map<String, AcumuladoEndpoint> porEndpoint = agruparPorEndpoint();
        Collection<AcumuladoEndpoint> acumulados = porEndpoint.values();
        long total = sumar(acumulados, a -> a.cantidad);
        CalculadoraPercentiles percentiles = calculadora(acumulados.stream().flatMap(a -> a.timers.stream()).toList());
        RendimientoGlobal global = new RendimientoGlobal(total, percentiles.percentil(CUANTIL_P50),
                percentiles.percentil(CUANTIL_P95), percentiles.percentil(CUANTIL_P99),
                proporcion((double) sumar(acumulados, a -> a.erroresCliente), total),
                proporcion((double) sumar(acumulados, a -> a.erroresServidor), total));
        List<EndpointRendimiento> endpoints = top(acumulados).stream().map(AcumuladoEndpoint::aRendimiento).toList();
        return new ResumenRendimiento(OffsetDateTime.now(clock), global, endpoints, slaRanking(porEndpoint),
                cacheRanking());
    }

    // --- Negocio ---------------------------------------------------------------------------

    /** Combina ordenes y transacciones por dia y completa con cero los dias sin actividad. */
    private List<ActividadDiariaMercado> serieMercado(LocalDate desde, LocalDate hasta) {
        Map<LocalDate, ActividadDiariaMercado> ordenesPorDia = indexar(
                repositorios.ordenes().contarOrdenesCreadasPorDia(desde, hasta));
        Map<LocalDate, ActividadDiariaMercado> transaccionesPorDia = indexar(
                repositorios.transacciones().resumirTransaccionesPorDia(desde, hasta));
        List<ActividadDiariaMercado> serie = new ArrayList<>();
        for (LocalDate dia = desde; !dia.isAfter(hasta); dia = dia.plusDays(1)) {
            ActividadDiariaMercado vacia = ActividadDiariaMercado.vacia(dia);
            ActividadDiariaMercado ordenes = ordenesPorDia.getOrDefault(dia, vacia);
            ActividadDiariaMercado transacciones = transaccionesPorDia.getOrDefault(dia, vacia);
            serie.add(new ActividadDiariaMercado(dia, ordenes.ordenesCompra(), ordenes.ordenesVenta(),
                    transacciones.emparejamientos(), transacciones.volumenCreditos()));
        }
        return serie;
    }

    /** Cotizaciones por dia, con dias vacios (0 y variacion nula) donde no hubo recalculos. */
    private List<ActividadDiariaCotizacion> serieCotizacion(LocalDate desde, LocalDate hasta) {
        Map<LocalDate, ActividadDiariaCotizacion> porDia = new HashMap<>();
        repositorios.cotizaciones().resumirPorDia(desde, hasta).forEach(fila -> porDia.put(fila.dia(), fila));
        List<ActividadDiariaCotizacion> serie = new ArrayList<>();
        for (LocalDate dia = desde; !dia.isAfter(hasta); dia = dia.plusDays(1)) {
            serie.add(porDia.getOrDefault(dia, ActividadDiariaCotizacion.vacia(dia)));
        }
        return serie;
    }

    /** Promedio de las variaciones diarias ponderado por la cantidad de cotizaciones con valor previo. */
    private static BigDecimal variacionPonderada(List<ActividadDiariaCotizacion> serie) {
        long totalConPrevio = 0;
        BigDecimal suma = BigDecimal.ZERO;
        for (ActividadDiariaCotizacion dia : serie) {
            if (dia.variacionPromedio() != null && dia.conPrevio() > 0) {
                suma = suma.add(dia.variacionPromedio().multiply(BigDecimal.valueOf(dia.conPrevio())));
                totalConPrevio += dia.conPrevio();
            }
        }
        return totalConPrevio == 0 ? null
                : suma.divide(BigDecimal.valueOf(totalConPrevio), 6, RoundingMode.HALF_UP);
    }

    private static Map<LocalDate, ActividadDiariaMercado> indexar(List<ActividadDiariaMercado> filas) {
        Map<LocalDate, ActividadDiariaMercado> indice = new HashMap<>();
        filas.forEach(fila -> indice.put(fila.dia(), fila));
        return indice;
    }

    private long tokensEnCirculacion() {
        return (long) MetricasNegocioMicrometer.tokensEnCirculacion(repositorios.tenencias(), repositorios.usuarios());
    }

    private EstrategiaActiva estrategiaActiva() {
        var estado = estrategias.consultar();
        return new EstrategiaActiva(estado.estrategiaActiva(), estado.nombreActivo());
    }

    // --- Tecnico ---------------------------------------------------------------------------

    /** Estado global y de cada componente, sin detalles (no expone rutas ni motor de base). */
    private Salud resumenSalud() {
        HealthEndpoint endpoint = salud.getIfAvailable();
        if (endpoint == null) {
            return new Salud("UNKNOWN", List.of());
        }
        HealthDescriptor descriptor = endpoint.health();
        List<ComponenteSalud> componentes = new ArrayList<>();
        if (descriptor instanceof CompositeHealthDescriptor compuesto) {
            compuesto.getComponents().forEach((nombre, componente) ->
                    componentes.add(new ComponenteSalud(nombre, codigoEstado(componente))));
        }
        componentes.sort(Comparator.comparing(ComponenteSalud::nombre));
        return new Salud(codigoEstado(descriptor), componentes);
    }

    private static String codigoEstado(HealthDescriptor descriptor) {
        return descriptor == null || descriptor.getStatus() == null ? "UNKNOWN" : descriptor.getStatus().getCode();
    }

    /** Requests HTTP agrupados por metodo y URI, sin los del propio monitoreo. */
    private ResumenRequests resumenRequests() {
        Collection<AcumuladoEndpoint> acumulados = agruparPorEndpoint().values();
        long total = sumar(acumulados, a -> a.cantidad);
        double tiempoTotal = acumulados.stream().mapToDouble(a -> a.tiempoTotalMs).sum();
        List<EndpointRequests> top = top(acumulados).stream().map(AcumuladoEndpoint::aEndpoint).toList();
        return new ResumenRequests(total, proporcion(tiempoTotal, total),
                proporcion((double) sumar(acumulados, a -> a.erroresCliente), total),
                proporcion((double) sumar(acumulados, a -> a.erroresServidor), total), top);
    }

    /**
     * Agrupa los timers de {@code http.server.requests} por metodo y URI (todos los status de un
     * endpoint quedan juntos), excluyendo los del propio monitoreo.
     */
    private Map<String, AcumuladoEndpoint> agruparPorEndpoint() {
        Map<String, AcumuladoEndpoint> porEndpoint = new LinkedHashMap<>();
        for (Timer timer : registro.find(HTTP_SERVER_REQUESTS).timers()) {
            String uri = timer.getId().getTag("uri");
            if (uri != null && PREFIJOS_EXCLUIDOS.stream().noneMatch(uri::startsWith)) {
                String metodo = Objects.requireNonNullElse(timer.getId().getTag("method"), "?");
                porEndpoint.computeIfAbsent(clave(metodo, uri), c -> new AcumuladoEndpoint(metodo, uri)).sumar(timer);
            }
        }
        return porEndpoint;
    }

    private static String clave(String metodo, String uri) {
        return metodo + " " + uri;
    }

    private static List<AcumuladoEndpoint> top(Collection<AcumuladoEndpoint> acumulados) {
        return acumulados.stream()
                .sorted(Comparator.comparingLong((AcumuladoEndpoint a) -> a.cantidad).reversed())
                .limit(MAXIMO_ENDPOINTS)
                .toList();
    }

    private static long sumar(Collection<AcumuladoEndpoint> acumulados, ToLongFunction<AcumuladoEndpoint> campo) {
        return acumulados.stream().mapToLong(campo).sum();
    }

    /** Suma los gauges con ese nombre (y etiqueta opcional); null si no existe ninguno. */
    private Double sumarGauges(String nombre, String etiqueta, String valor) {
        var busqueda = registro.find(nombre);
        if (etiqueta != null) {
            busqueda = busqueda.tag(etiqueta, valor);
        }
        Collection<Gauge> gauges = busqueda.gauges();
        if (gauges.isEmpty()) {
            return null;
        }
        return gauges.stream().mapToDouble(Gauge::value)
                .filter(v -> !Double.isNaN(v) && v >= 0)
                .sum();
    }

    private Double uptimeSegundos() {
        TimeGauge uptime = registro.find("process.uptime").timeGauge();
        return uptime == null ? null : uptime.value(TimeUnit.SECONDS);
    }

    private static Double proporcion(double parte, long total) {
        return total == 0 ? null : parte / total;
    }

    // --- Rendimiento -----------------------------------------------------------------------

    /**
     * SLA del ranking: se cumple si el p95 no supera el objetivo, es decir, si al menos el 95 %
     * de las muestras quedo dentro del objetivo. Combina todos los status del endpoint.
     */
    private SlaRanking slaRanking(Map<String, AcumuladoEndpoint> porEndpoint) {
        AcumuladoEndpoint ranking = porEndpoint.get(clave(METODO_GET, URI_RANKING));
        CalculadoraPercentiles calculadora = ranking == null
                ? CalculadoraPercentiles.combinar(List.of()) : ranking.calculadora();
        Double dentroObjetivo = calculadora.proporcionHasta((double) objetivoP95RankingMs);
        Boolean cumple = null;
        if (dentroObjetivo != null) {
            cumple = dentroObjetivo >= CUANTIL_P95;
        }
        return new SlaRanking(objetivoP95RankingMs, calculadora.percentil(CUANTIL_P95), dentroObjetivo,
                calculadora.proporcionHasta(UN_SEGUNDO_MS), calculadora.muestras(), cumple);
    }

    /** Estadisticas de la cache del ranking que publica el binder de Caffeine. */
    private CacheRanking cacheRanking() {
        long aciertos = consultasCacheRanking("hit");
        long fallos = consultasCacheRanking("miss");
        return new CacheRanking(aciertos, fallos, proporcion((double) aciertos, aciertos + fallos),
                sumarGauges("cache.size", TAG_CACHE, CotizacionService.CACHE_RANKING));
    }

    private long consultasCacheRanking(String resultado) {
        return Math.round(registro.find("cache.gets")
                .tag(TAG_CACHE, CotizacionService.CACHE_RANKING)
                .tag("result", resultado)
                .functionCounters().stream()
                .mapToDouble(FunctionCounter::count)
                .sum());
    }

    /**
     * Buckets del histograma del timer en milisegundos, mas un bucket {@code +Infinity} con el
     * total. Vacio si el timer no publica histograma.
     */
    private static List<CalculadoraPercentiles.Bucket> buckets(Timer timer) {
        HistogramSnapshot snapshot = timer.takeSnapshot();
        CountAtBucket[] conteos = snapshot.histogramCounts();
        if (conteos.length == 0) {
            return List.of();
        }
        List<CalculadoraPercentiles.Bucket> buckets = new ArrayList<>(conteos.length + 1);
        for (CountAtBucket conteo : conteos) {
            buckets.add(new CalculadoraPercentiles.Bucket(conteo.bucket(TimeUnit.MILLISECONDS), conteo.count()));
        }
        buckets.add(new CalculadoraPercentiles.Bucket(Double.POSITIVE_INFINITY, (double) snapshot.count()));
        return buckets;
    }

    private static CalculadoraPercentiles calculadora(Collection<Timer> timers) {
        return CalculadoraPercentiles.combinar(timers.stream().map(ObservabilidadServiceImpl::buckets).toList());
    }

    /** Acumulador mutable de un endpoint mientras se recorren los timers. */
    private static final class AcumuladoEndpoint {
        private final String metodo;
        private final String uri;
        private final List<Timer> timers = new ArrayList<>();
        private long cantidad;
        private double tiempoTotalMs;
        private long erroresCliente;
        private long erroresServidor;

        private AcumuladoEndpoint(String metodo, String uri) {
            this.metodo = metodo;
            this.uri = uri;
        }

        private void sumar(Timer timer) {
            long cantidadTimer = timer.count();
            String outcome = timer.getId().getTag("outcome");
            timers.add(timer);
            cantidad += cantidadTimer;
            tiempoTotalMs += timer.totalTime(TimeUnit.MILLISECONDS);
            if ("CLIENT_ERROR".equals(outcome)) {
                erroresCliente += cantidadTimer;
            } else if ("SERVER_ERROR".equals(outcome)) {
                erroresServidor += cantidadTimer;
            }
        }

        /** Percentiles del endpoint sumando los buckets de todos sus status. */
        private CalculadoraPercentiles calculadora() {
            return ObservabilidadServiceImpl.calculadora(timers);
        }

        private EndpointRequests aEndpoint() {
            return new EndpointRequests(metodo, uri, cantidad, erroresCliente, erroresServidor,
                    proporcion(tiempoTotalMs, cantidad));
        }

        private EndpointRendimiento aRendimiento() {
            CalculadoraPercentiles percentiles = calculadora();
            return new EndpointRendimiento(metodo, uri, cantidad, proporcion((double) erroresCliente, cantidad),
                    proporcion((double) erroresServidor, cantidad), percentiles.percentil(CUANTIL_P50),
                    percentiles.percentil(CUANTIL_P95), percentiles.percentil(CUANTIL_P99));
        }
    }
}
