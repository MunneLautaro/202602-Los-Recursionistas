package unq.losrecursionistas.backend.controller.dto.cotizacion;

import unq.losrecursionistas.backend.model.Cotizacion;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record SerieCotizacionComparacionResponse(Long jugadorId, List<PuntoCotizacionComparacionResponse> puntos) {
    public record PuntoCotizacionComparacionResponse(LocalDateTime fecha, BigDecimal valor) {
    }

    public static SerieCotizacionComparacionResponse desde(Long jugadorId, List<Cotizacion> cotizaciones) {
        List<PuntoCotizacionComparacionResponse> puntos = cotizaciones.stream()
                .map(cotizacion -> new PuntoCotizacionComparacionResponse(
                        cotizacion.getTimestampCalculo(), cotizacion.getValor()))
                .toList();
        return new SerieCotizacionComparacionResponse(jugadorId, puntos);
    }
}
