package unq.losrecursionistas.backend.persistence.repository.interfaces;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import unq.losrecursionistas.backend.model.Cotizacion;
import unq.losrecursionistas.backend.model.RankingCotizacion;

public interface RepositorioCotizacion {
    Cotizacion guardar(Cotizacion cotizacion);
    Cotizacion vigente(Long jugadorId);
    Page<Cotizacion> buscarPorJugador(Long jugadorId, java.time.LocalDate desde,
                                      java.time.LocalDate hasta, Pageable pageable);

    java.util.List<Cotizacion> buscarSeriePorJugador(Long jugadorId, java.time.LocalDate desde,
                                                     java.time.LocalDate hasta, int limite);

    Page<RankingCotizacion> buscarRanking(Long ligaId, String posicion, String estrategia, Pageable pageable);

    java.util.List<unq.losrecursionistas.backend.model.ActividadDiariaCotizacion> resumirPorDia(
            java.time.LocalDate desde, java.time.LocalDate hasta);
}
