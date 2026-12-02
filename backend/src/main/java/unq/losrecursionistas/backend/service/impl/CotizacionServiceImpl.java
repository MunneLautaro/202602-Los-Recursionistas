package unq.losrecursionistas.backend.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import unq.losrecursionistas.backend.exceptions.ExcepcionRecursoNoEncontrado;
import unq.losrecursionistas.backend.exceptions.ExcepcionValidacion;
import unq.losrecursionistas.backend.model.Cotizacion;
import unq.losrecursionistas.backend.model.EstadisticaPartido;
import unq.losrecursionistas.backend.model.Jugador;
import unq.losrecursionistas.backend.model.RankingCotizacion;
import unq.losrecursionistas.backend.persistence.repository.interfaces.RepositorioConfiguracionEstrategia;
import unq.losrecursionistas.backend.persistence.repository.interfaces.RepositorioCotizacion;
import unq.losrecursionistas.backend.persistence.repository.interfaces.RepositorioEstadisticaPartido;
import unq.losrecursionistas.backend.persistence.repository.interfaces.RepositorioJugador;
import unq.losrecursionistas.backend.service.interfaces.CotizacionService;
import unq.losrecursionistas.backend.service.interfaces.EstrategiaCotizacion;
import unq.losrecursionistas.backend.service.interfaces.MetricasNegocio;
import unq.losrecursionistas.backend.service.interfaces.ParametrosCotizacion;
import unq.losrecursionistas.backend.service.interfaces.ResumenRendimiento;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
@Transactional
public class CotizacionServiceImpl implements CotizacionService {
    private static final ZoneId ZONA_ARGENTINA = ZoneId.of("America/Argentina/Buenos_Aires");
    /** Tope de puntos para el grafico: se devuelven los mas recientes dentro del rango. */
    public static final int MAX_PUNTOS_SERIE = 500;
    private static final int MIN_JUGADORES_COMPARACION = 2;
    private static final int MAX_JUGADORES_COMPARACION = 3;
    private static final int MAX_DIAS_COMPARACION = 90;

    private static final Logger log = LoggerFactory.getLogger(CotizacionServiceImpl.class);
    private final RepositorioJugador jugadores;
    private final RepositorioEstadisticaPartido estadisticas;
    private final RepositorioCotizacion cotizaciones;
    private final Map<String, EstrategiaCotizacion> estrategias;
    private final RepositorioConfiguracionEstrategia configuracionEstrategia;
    private final String estrategiaActiva;
    private final int ventanaDias;
    private final BigDecimal valorBase;
    private final BigDecimal factorEscala;
    private final AtomicBoolean recalculoActivo = new AtomicBoolean();
    private final MetricasNegocio metricas;

    @Autowired
    public CotizacionServiceImpl(RepositorioJugador jugadores,
                                 RepositorioEstadisticaPartido estadisticas,
                                 RepositorioCotizacion cotizaciones,
                                 Map<String, EstrategiaCotizacion> estrategias,
                                 RepositorioConfiguracionEstrategia configuracionEstrategia,
                                 @Value("${cotizacion.estrategia.activa:PERFORMANCE_GENERAL}") String estrategiaActiva,
                                 @Value("${cotizacion.ventana-dias:7}") int ventanaDias,
                                 @Value("${cotizacion.valor-base:100}") BigDecimal valorBase,
                                 @Value("${cotizacion.factor-escala:900}") BigDecimal factorEscala,
                                 MetricasNegocio metricas) {
        this.jugadores = jugadores;
        this.estadisticas = estadisticas;
        this.cotizaciones = cotizaciones;
        this.estrategias = estrategias;
        this.configuracionEstrategia = configuracionEstrategia;
        this.estrategiaActiva = estrategiaActiva;
        this.ventanaDias = ventanaDias;
        this.valorBase = valorBase;
        this.factorEscala = factorEscala;
        this.metricas = metricas;
    }

    public CotizacionServiceImpl(RepositorioJugador jugadores,
                                 RepositorioEstadisticaPartido estadisticas,
                                 RepositorioCotizacion cotizaciones,
                                 Map<String, EstrategiaCotizacion> estrategias,
                                 RepositorioConfiguracionEstrategia configuracionEstrategia,
                                 String estrategiaActiva,
                                 int ventanaDias,
                                 BigDecimal valorBase,
                                 BigDecimal factorEscala) {
        this(jugadores, estadisticas, cotizaciones, estrategias, configuracionEstrategia, estrategiaActiva,
                ventanaDias, valorBase, factorEscala, MetricasNegocio.SIN_REGISTRO);
    }

    public CotizacionServiceImpl(RepositorioJugador jugadores,
                                 RepositorioEstadisticaPartido estadisticas,
                                 RepositorioCotizacion cotizaciones,
                                 Map<String, EstrategiaCotizacion> estrategias,
                                 String estrategiaActiva,
                                 int ventanaDias,
                                 BigDecimal valorBase,
                                 BigDecimal factorEscala) {
        this.jugadores = jugadores;
        this.estadisticas = estadisticas;
        this.cotizaciones = cotizaciones;
        this.estrategias = estrategias;
        this.configuracionEstrategia = null;
        this.estrategiaActiva = estrategiaActiva;
        this.ventanaDias = ventanaDias;
        this.valorBase = valorBase;
        this.factorEscala = factorEscala;
        this.metricas = MetricasNegocio.SIN_REGISTRO;
    }

    // Las anotaciones de cache no aplican a llamadas internas (no pasan por el proxy):
    // cada punto de entrada publico invalida el ranking por su cuenta.
    @Override
    @CacheEvict(cacheNames = CACHE_RANKING, allEntries = true)
    public void recalcular() {
        LocalDate fin = LocalDate.now(ZONA_ARGENTINA);
        recalcular(jugadores.obtenerJugadoresActivos(), fin.minusDays(ventanaDias), fin);
    }

    @Override
    @CacheEvict(cacheNames = CACHE_RANKING, allEntries = true)
    public void recalcular(LocalDate inicio, LocalDate fin) {
        recalcular(jugadores.obtenerJugadoresActivos(), inicio, fin);
    }

    @Override
    @CacheEvict(cacheNames = CACHE_RANKING, allEntries = true)
    public void recalcular(List<Jugador> jugadoresElegibles, LocalDate inicio, LocalDate fin) {
        long comienzo = System.nanoTime();
        try {
            ResultadoParcial resultado = ejecutarRecalculo(jugadoresElegibles, inicio, fin);
            metricas.registrarRecalculo(new MetricasNegocio.ResultadoRecalculo(true,
                    Duration.ofNanos(System.nanoTime() - comienzo), resultado.guardadas(),
                    resultado.variacionPromedio()));
        } catch (RuntimeException excepcion) {
            metricas.registrarRecalculo(new MetricasNegocio.ResultadoRecalculo(false,
                    Duration.ofNanos(System.nanoTime() - comienzo), 0, null));
            throw excepcion;
        }
    }

    private ResultadoParcial ejecutarRecalculo(List<Jugador> jugadoresElegibles, LocalDate inicio, LocalDate fin) {
        String codigoEstrategia = resolverCodigoEstrategia();
        EstrategiaCotizacion estrategia = obtenerEstrategiaActiva(codigoEstrategia);
        if (estrategia == null || valorBase == null || factorEscala == null || inicio == null
                || fin == null || inicio.isAfter(fin)) {
            throw new IllegalStateException("La estrategia o ventana de cotizacion es invalida");
        }

        List<ResumenJugador> resumenes = resumirElegibles(jugadoresElegibles, inicio, fin);
        Map<String, Integer> maximos = maximos(resumenes);
        ParametrosCotizacion parametros = new ParametrosCotizacion(valorBase, factorEscala, Map.of());
        int guardadas = 0;
        int conPrevio = 0;
        BigDecimal sumaVariaciones = BigDecimal.ZERO;
        for (ResumenJugador item : resumenes) {
            try {
                BigDecimal valor = estrategia.calcular(item.resumen, item.jugador.getPosicion(), maximos, parametros);
                Cotizacion previa = cotizaciones.vigente(item.jugador.getId());
                cotizaciones.guardar(Cotizacion.crear(item.jugador, valor, LocalDateTime.now(ZONA_ARGENTINA),
                        codigoEstrategia, inicio, fin));
                guardadas++;
                if (previa != null && previa.getValor() != null && previa.getValor().signum() > 0) {
                    sumaVariaciones = sumaVariaciones.add(valor.subtract(previa.getValor())
                            .divide(previa.getValor(), MathContext.DECIMAL64));
                    conPrevio++;
                }
                log.info("Cotización recalculada para jugador '{}' (ID: {}): ${}",
                        item.jugador.getNombre(), item.jugador.getId(), valor);
            } catch (RuntimeException ex) {
                log.error("No se pudo calcular la cotizacion del jugador {}", item.jugador.getId(), ex);
            }
        }
        BigDecimal variacionPromedio = conPrevio == 0 ? null
                : sumaVariaciones.divide(BigDecimal.valueOf(conPrevio), MathContext.DECIMAL64)
                .setScale(6, RoundingMode.HALF_UP);
        return new ResultadoParcial(guardadas, variacionPromedio);
    }

    /** Resumen de rendimiento de los jugadores activos, vinculados a WhoScored y con datos en la ventana. */
    private List<ResumenJugador> resumirElegibles(List<Jugador> jugadoresElegibles, LocalDate inicio, LocalDate fin) {
        List<ResumenJugador> resumenes = new ArrayList<>();
        for (Jugador jugador : jugadoresElegibles) {
            if (jugador.isActivo() && jugador.getIdWhoscored() != null && jugador.getId() != null) {
                List<EstadisticaPartido> datos =
                        estadisticas.buscarPorJugadorYRango(jugador.getId(), inicio, fin);
                if (!datos.isEmpty()) {
                    resumenes.add(new ResumenJugador(jugador, resumir(datos)));
                }
            }
        }
        return resumenes;
    }

    /** Cotizaciones guardadas en un recalculo y variacion promedio respecto del valor previo. */
    private record ResultadoParcial(int guardadas, BigDecimal variacionPromedio) {
    }

    private String resolverCodigoEstrategia() {
        if (configuracionEstrategia == null) {
            return estrategiaActiva;
        }
        var configuracion = configuracionEstrategia.buscar();
        return configuracion == null ? estrategiaActiva : configuracion.getEstrategiaActiva();
    }

    private EstrategiaCotizacion obtenerEstrategiaActiva(String codigo) {
        EstrategiaCotizacion estrategia = estrategias.get(codigo);
        if (estrategia != null) {
            return estrategia;
        }
        String buscado = normalizarCodigo(codigo);
        return estrategias.entrySet().stream()
                .filter(entry -> normalizarCodigo(entry.getKey()).equals(buscado))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElseThrow(() -> new ExcepcionValidacion(
                        "Estrategia de cotización no encontrada: " + codigo));
    }

    /**
     * Codigo comparable con el nombre del bean: el codigo configurado y persistido
     * ({@code PERFORMANCE_GENERAL}) equivale al bean en camelCase ({@code performanceGeneral}).
     */
    private static String normalizarCodigo(String codigo) {
        return codigo == null ? "" : codigo.replace("_", "").toLowerCase(Locale.ROOT);
    }

    @Override
    @CacheEvict(cacheNames = CACHE_RANKING, allEntries = true)
    public void asegurarCotizacionInicial(Jugador jugador) {
        if (jugador == null || !jugador.isActivo() || jugador.getId() == null) {
            return;
        }
        if (cotizaciones.vigente(jugador.getId()) == null) {
            BigDecimal valor = (valorBase != null && valorBase.signum() > 0) ? valorBase : BigDecimal.valueOf(100);
            LocalDate hoy = LocalDate.now(ZONA_ARGENTINA);
            Cotizacion cotizacion = Cotizacion.crear(jugador, valor, LocalDateTime.now(ZONA_ARGENTINA),
                    "VALOR_BASE_INICIAL", hoy.minusDays(ventanaDias), hoy);
            cotizaciones.guardar(cotizacion);
            log.info("Cotización inicial base creada para el jugador '{}' (ID: {}): ${}",
                    jugador.getNombre(), jugador.getId(), valor);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Cotizacion> historial(Long jugadorId, LocalDate desde, LocalDate hasta,
                                      int pagina, int tamano) {
        validarPagina(pagina, tamano);
        validarRangoYJugador(jugadorId, desde, hasta);
        var page = PageRequest.of(pagina, tamano,
                Sort.by(Sort.Order.desc("timestampCalculo"), Sort.Order.desc("id")));
        return cotizaciones.buscarPorJugador(jugadorId, desde, hasta, page);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Cotizacion> serie(Long jugadorId, LocalDate desde, LocalDate hasta) {
        return buscarSerie(jugadorId, desde, hasta);
    }

    private List<Cotizacion> buscarSerie(Long jugadorId, LocalDate desde, LocalDate hasta) {
        validarRangoYJugador(jugadorId, desde, hasta);
        return cotizaciones.buscarSeriePorJugador(jugadorId, desde, hasta, MAX_PUNTOS_SERIE);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, List<Cotizacion>> compararSeries(List<Long> jugadorIds, LocalDate desde, LocalDate hasta) {
        validarJugadoresComparacion(jugadorIds);
        validarRangoComparacion(desde, hasta);

        Map<Long, List<Cotizacion>> resultado = new LinkedHashMap<>();
        for (Long jugadorId : jugadorIds) {
            resultado.put(jugadorId, buscarSerie(jugadorId, desde, hasta));
        }
        return resultado;
    }

    private void validarJugadoresComparacion(List<Long> jugadorIds) {
        if (jugadorIds == null
                || jugadorIds.size() < MIN_JUGADORES_COMPARACION
                || jugadorIds.size() > MAX_JUGADORES_COMPARACION
                || jugadorIds.stream().anyMatch(Objects::isNull)
                || new HashSet<>(jugadorIds).size() != jugadorIds.size()) {
            throw new ExcepcionValidacion("Debe seleccionar entre 2 y 3 jugadores diferentes");
        }
    }

    private void validarRangoComparacion(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null || desde.isAfter(hasta)
                || ChronoUnit.DAYS.between(desde, hasta) >= MAX_DIAS_COMPARACION) {
            throw new ExcepcionValidacion("El rango de comparacion debe ser de hasta 90 dias");
        }
    }

    private void validarRangoYJugador(Long jugadorId, LocalDate desde, LocalDate hasta) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new ExcepcionValidacion("El rango de fechas es invalido");
        }
        if (!jugadores.existe(jugadorId)) {
            throw new ExcepcionRecursoNoEncontrado("No existe el jugador con el id: " + jugadorId);
        }
    }

    /**
     * La clave de cache son los parametros y no incluye la estrategia activa (evita leerla en
     * cada consulta): el cambio de estrategia invalida toda la cache. Las excepciones de
     * validacion no se cachean.
     */
    @Override
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CACHE_RANKING)
    public Page<RankingCotizacion> ranking(Long ligaId, String posicion, int pagina, int tamano) {
        validarPagina(pagina, tamano);
        return cotizaciones.buscarRanking(ligaId, normalizarPosicion(posicion),
                resolverCodigoEstrategia(), PageRequest.of(pagina, tamano));
    }

    @Override
    public boolean reservarRecalculo() {
        return recalculoActivo.compareAndSet(false, true);
    }

    @Override
    public void liberarRecalculo() {
        recalculoActivo.set(false);
    }

    @Override
    public boolean estaRecalculoActivo() {
        return recalculoActivo.get();
    }

    private void validarPagina(int pagina, int tamano) {
        if (pagina < 0 || tamano <= 0 || tamano > 100) {
            throw new ExcepcionValidacion("Los parametros de paginacion son invalidos");
        }
    }

    private String normalizarPosicion(String posicion) {
        if (posicion == null || posicion.isBlank()) return null;
        return java.text.Normalizer.normalize(posicion, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[\\s_-]", "");
    }

    private ResumenRendimiento resumir(List<EstadisticaPartido> datos) {
        return new ResumenRendimiento(
                datos.stream().mapToInt(d -> entero(d.getGoles())).sum(),
                datos.stream().mapToInt(d -> entero(d.getAsistencias())).sum(),
                datos.stream().mapToInt(d -> entero(d.getTiros())).sum(),
                datos.stream().mapToInt(d -> entero(d.getPasesClave())).sum(),
                datos.stream().mapToInt(d -> entero(d.getRegates())).sum(),
                datos.stream().mapToInt(d -> entero(d.getTackles())).sum(),
                datos.stream().mapToInt(d -> entero(d.getIntercepciones())).sum(),
                datos.stream().mapToInt(d -> entero(d.getMinutos())).sum(),
                datos.stream().map(d -> d.getRating() == null ? BigDecimal.ZERO : d.getRating())
                        .reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    private Map<String, Integer> maximos(List<ResumenJugador> resumenes) {
        Map<String, Integer> resultado = new HashMap<>();
        resultado.put("goles", max(resumenes, r -> r.resumen.goles()));
        resultado.put("asistencias", max(resumenes, r -> r.resumen.asistencias()));
        resultado.put("tiros", max(resumenes, r -> r.resumen.tiros()));
        resultado.put("pasesClave", max(resumenes, r -> r.resumen.pasesClave()));
        resultado.put("regates", max(resumenes, r -> r.resumen.regates()));
        resultado.put("tackles", max(resumenes, r -> r.resumen.tackles()));
        resultado.put("intercepciones", max(resumenes, r -> r.resumen.intercepciones()));
        resultado.put("minutos", max(resumenes, r -> r.resumen.minutos()));
        resultado.put("rating", max(resumenes, r -> r.resumen.rating().intValue()));
        return resultado;
    }

    private int max(List<ResumenJugador> items, java.util.function.ToIntFunction<ResumenJugador> fn) {
        return items.stream().mapToInt(fn).max().orElse(0);
    }

    private int entero(Integer valor) { return valor == null ? 0 : valor; }

    private record ResumenJugador(Jugador jugador, ResumenRendimiento resumen) {}
}
