package unq.losrecursionistas.backend.persistence.sql;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import unq.losrecursionistas.backend.model.Cotizacion;

@Repository
public interface CotizacionDAOSQL extends JpaRepository<Cotizacion, Long> {
    java.util.Optional<Cotizacion> findFirstByJugadorIdOrderByTimestampCalculoDesc(Long jugadorId);
    @Query("""
            SELECT c FROM Cotizacion c
            WHERE c.jugador.id = :jugadorId
              AND c.timestampCalculo >= :desde
              AND c.timestampCalculo < :hasta
            """)
    Page<Cotizacion> buscarPorJugador(@Param("jugadorId") Long jugadorId,
                                      @Param("desde") java.time.LocalDateTime desde,
                                      @Param("hasta") java.time.LocalDateTime hasta,
                                      Pageable pageable);

    @Query("""
            SELECT c FROM Cotizacion c
            WHERE c.jugador.id = :jugadorId
              AND c.timestampCalculo >= :desde
              AND c.timestampCalculo < :hasta
            ORDER BY c.timestampCalculo DESC, c.id DESC
            """)
    java.util.List<Cotizacion> buscarSeriePorJugador(@Param("jugadorId") Long jugadorId,
                                                     @Param("desde") java.time.LocalDateTime desde,
                                                     @Param("hasta") java.time.LocalDateTime hasta,
                                                     Pageable limite);

    /**
     * Jugadores del ranking: los que tienen cotizacion vigente (la ultima por
     * {@code timestamp_calculo DESC, id DESC}, igual que el mercado) calculada con la
     * estrategia indicada. El LATERAL lee una entrada del indice
     * {@code idx_cotizacion_jugador_timestamp_id} por jugador en lugar de numerar toda la
     * tabla. Lo comparten la consulta y su conteo para que cuenten los mismos jugadores.
     */
    String RANKING_DESDE = """
            FROM jugadores j
            JOIN equipos e ON e.id = j.equipo_id
            LEFT JOIN ligas l ON l.id = e.liga_id
            JOIN LATERAL (
                SELECT c.valor, c.estrategia_usada
                FROM cotizaciones c
                WHERE c.jugador_id = j.id
                ORDER BY c.timestamp_calculo DESC, c.id DESC
                LIMIT 1
            ) actual ON actual.estrategia_usada = :estrategia
            """;

    String RANKING_FILTROS = """
            WHERE (:ligaId IS NULL OR l.id = :ligaId)
              AND (:posicion IS NULL OR
                   LOWER(REPLACE(REPLACE(REPLACE(
                       TRANSLATE(COALESCE(j.posicion, ''), 'ÁÉÍÓÚÜÑáéíóúüñ',
                                   'AEIOUUNaeiouun'), ' ', ''), '-', ''), '_', ''))
                   = :posicion)
            """;


    @Query(value = """
            SELECT j.id AS jugadorId, j.nombre AS nombre, j.posicion AS posicion,
                   e.nombre AS equipo, l.nombre AS liga,
                   actual.valor AS valorActual, anterior.valor AS valorAnterior,
                   CASE WHEN anterior.valor IS NULL THEN NULL
                        ELSE ABS(actual.valor - anterior.valor) END AS variacion
            """ + RANKING_DESDE + """
            LEFT JOIN LATERAL (
                SELECT c.valor
                FROM cotizaciones c
                WHERE c.jugador_id = j.id
                ORDER BY c.timestamp_calculo DESC, c.id DESC
                OFFSET 1 LIMIT 1
            ) anterior ON TRUE
            """ + RANKING_FILTROS + """
            ORDER BY actual.valor DESC, j.id ASC
            """,
            countQuery = "SELECT COUNT(*) " + RANKING_DESDE + RANKING_FILTROS,
            nativeQuery = true)
    Page<RankingProyeccion> buscarRanking(@Param("ligaId") Long ligaId,
                                          @Param("posicion") String posicion,
                                          @Param("estrategia") String estrategia,
                                          Pageable pageable);

    /**
     * Cotizaciones por dia con su variacion promedio respecto del valor previo de cada jugador.
     * El LAG recorre toda la historia del jugador, asi la primera cotizacion del rango tambien
     * tiene previo. timestamp_calculo se persiste en hora local argentina.
     */
    @Query(value = """
            WITH con_previo AS (
                SELECT c.jugador_id, c.timestamp_calculo, c.valor,
                       LAG(c.valor) OVER (PARTITION BY c.jugador_id ORDER BY c.timestamp_calculo, c.id) AS previo
                FROM cotizaciones c
            )
            SELECT CAST(timestamp_calculo AS DATE) AS dia,
                   COUNT(DISTINCT jugador_id) AS jugadores,
                   AVG(CASE WHEN previo IS NOT NULL AND previo > 0 THEN (valor - previo) / previo END) AS variacionPromedio,
                   COUNT(CASE WHEN previo IS NOT NULL AND previo > 0 THEN 1 END) AS conPrevio
            FROM con_previo
            WHERE CAST(timestamp_calculo AS DATE) BETWEEN :desde AND :hasta
            GROUP BY 1
            """, nativeQuery = true)
    java.util.List<CotizacionesPorDiaProyeccion> resumirPorDia(@Param("desde") java.time.LocalDate desde,
                                                               @Param("hasta") java.time.LocalDate hasta);

    interface CotizacionesPorDiaProyeccion {
        Object getDia();
        Number getJugadores();
        Number getVariacionPromedio();
        Number getConPrevio();
    }

    interface RankingProyeccion {
        Long getJugadorId();
        String getNombre();
        String getPosicion();
        String getEquipo();
        String getLiga();
        java.math.BigDecimal getValorActual();
        java.math.BigDecimal getValorAnterior();
        java.math.BigDecimal getVariacion();
    }
}
