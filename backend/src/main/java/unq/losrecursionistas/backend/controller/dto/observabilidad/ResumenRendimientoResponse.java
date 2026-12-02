package unq.losrecursionistas.backend.controller.dto.observabilidad;

import unq.losrecursionistas.backend.service.interfaces.ObservabilidadService;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Respuesta de GET /api/admin/observabilidad/rendimiento. Los percentiles son aproximados por
 * buckets y acumulan desde el ultimo reinicio; las latencias estan en milisegundos.
 */
public record ResumenRendimientoResponse(OffsetDateTime instante, Global global, List<Endpoint> endpoints,
                                         SlaRanking slaRanking, CacheRanking cacheRanking) {

    public static ResumenRendimientoResponse desde(ObservabilidadService.ResumenRendimiento resumen) {
        var global = resumen.global();
        var sla = resumen.slaRanking();
        var cache = resumen.cacheRanking();
        return new ResumenRendimientoResponse(resumen.instante(),
                new Global(global.total(), global.p50Ms(), global.p95Ms(), global.p99Ms(),
                        global.tasaErrorCliente(), global.tasaErrorServidor()),
                resumen.endpoints().stream()
                        .map(e -> new Endpoint(e.metodo(), e.uri(), e.cantidad(), e.tasaErrorCliente(),
                                e.tasaErrorServidor(), e.p50Ms(), e.p95Ms(), e.p99Ms()))
                        .toList(),
                new SlaRanking(sla.objetivoP95Ms(), sla.p95Ms(), sla.proporcionDentroObjetivo(),
                        sla.proporcionDentroUnSegundo(), sla.muestras(), sla.cumple()),
                new CacheRanking(cache.aciertos(), cache.fallos(), cache.tasaAciertos(), cache.entradas()));
    }

    public record Global(long total, Double p50Ms, Double p95Ms, Double p99Ms, Double tasaErrorCliente,
                         Double tasaErrorServidor) {
    }

    public record Endpoint(String metodo, String uri, long cantidad, Double tasaErrorCliente,
                           Double tasaErrorServidor, Double p50Ms, Double p95Ms, Double p99Ms) {
    }

    public record SlaRanking(long objetivoP95Ms, Double p95Ms, Double proporcionDentroObjetivo,
                             Double proporcionDentroUnSegundo, long muestras, Boolean cumple) {
    }

    public record CacheRanking(long aciertos, long fallos, Double tasaAciertos, Double entradas) {
    }
}
