package unq.losrecursionistas.backend.persistence.repository.interfaces;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import unq.losrecursionistas.backend.model.ActividadDiariaMercado;
import unq.losrecursionistas.backend.model.Orden;
import unq.losrecursionistas.backend.model.TipoOrden;

import java.math.BigDecimal;
import java.util.List;

public interface RepositorioOrden {
    Orden guardar(Orden orden);
    List<Orden> buscarCompatiblesBloqueadas(Long jugadorId, TipoOrden tipo,
                                             BigDecimal precio, Long usuarioId);
    Page<Orden> buscarActivas(Long jugadorId, TipoOrden tipo, Pageable pageable);
    Page<Orden> buscarActivas(Long jugadorId, TipoOrden tipo, String jugadorNombre,
                              Pageable pageable);
    Page<Orden> buscarPorUsuario(Long usuarioId, Pageable pageable);
    Orden buscarLiquidezInicialBloqueada(Long usuarioId, Long jugadorId);
    /**
     * Ordenes creadas por usuarios por dia (America/Argentina/Buenos_Aires), solo los dias con datos.
     * El rango esta acotado a 90 dias.
     */
    List<ActividadDiariaMercado> contarOrdenesCreadasPorDia(java.time.LocalDate desde, java.time.LocalDate hasta);
}
