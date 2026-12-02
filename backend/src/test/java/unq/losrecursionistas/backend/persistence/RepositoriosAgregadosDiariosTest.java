package unq.losrecursionistas.backend.persistence;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import unq.losrecursionistas.backend.model.ActividadDiariaCotizacion;
import unq.losrecursionistas.backend.model.ActividadDiariaMercado;
import unq.losrecursionistas.backend.model.Cotizacion;
import unq.losrecursionistas.backend.persistence.repository.impl.RepositorioCotizacionImpl;
import unq.losrecursionistas.backend.persistence.repository.impl.RepositorioOrdenImpl;
import unq.losrecursionistas.backend.persistence.repository.impl.RepositorioTransaccionMercadoImpl;
import unq.losrecursionistas.backend.persistence.sql.CotizacionDAOSQL;
import unq.losrecursionistas.backend.persistence.sql.OrdenDAOSQL;
import unq.losrecursionistas.backend.persistence.sql.TransaccionMercadoDAOSQL;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RepositoriosAgregadosDiariosTest {

    private static final LocalDate DESDE = LocalDate.of(2026, 11, 1);
    private static final LocalDate HASTA = LocalDate.of(2026, 11, 7);

    private final OrdenDAOSQL ordenes = mock(OrdenDAOSQL.class);
    private final TransaccionMercadoDAOSQL transacciones = mock(TransaccionMercadoDAOSQL.class);
    private final CotizacionDAOSQL cotizaciones = mock(CotizacionDAOSQL.class);

    @Test
    void ordenesPorDiaSeparaCompraYVentaYAceptaLosTiposDeFechaNativos() {
        var segundoDia = DESDE.plusDays(1);
        var filas = List.of(
                filaOrden(java.sql.Date.valueOf(segundoDia), "COMPRA", 3L),
                filaOrden(DESDE, "VENTA", 2),
                filaOrden(segundoDia.toString(), "VENTA", null),
                filaOrden(DESDE, "COMPRA", 1));
        when(ordenes.contarCreadasPorDia(DESDE, HASTA)).thenReturn(filas);

        var serie = new RepositorioOrdenImpl(ordenes).contarOrdenesCreadasPorDia(DESDE, HASTA);

        assertThat(serie).containsExactly(
                new ActividadDiariaMercado(DESDE, 1, 2, 0, ActividadDiariaMercado.vacia(DESDE).volumenCreditos()),
                new ActividadDiariaMercado(segundoDia, 3, 0, 0,
                        ActividadDiariaMercado.vacia(segundoDia).volumenCreditos()));
    }

    @Test
    void transaccionesPorDiaQuedanOrdenadasYConVolumenEnDosDecimales() {
        var filas = List.of(
                filaTransaccion(HASTA, 4, new BigDecimal("10.555")),
                filaTransaccion(DESDE, 1, null));
        when(transacciones.resumirPorDia(DESDE, HASTA)).thenReturn(filas);

        var serie = new RepositorioTransaccionMercadoImpl(transacciones).resumirTransaccionesPorDia(DESDE, HASTA);

        assertThat(serie).extracting(ActividadDiariaMercado::dia).containsExactly(DESDE, HASTA);
        assertThat(serie.get(0).volumenCreditos()).isNull();
        assertThat(serie.get(1).emparejamientos()).isEqualTo(4);
        assertThat(serie.get(1).volumenCreditos()).isEqualByComparingTo("10.56");
    }

    @Test
    void cotizacionesPorDiaConviertenVariacionesNoDecimalesASeisDecimales() {
        var filas = List.of(
                filaCotizacion(HASTA, 5, 0.125d, 4),
                filaCotizacion(DESDE, 2, null, null));
        when(cotizaciones.resumirPorDia(DESDE, HASTA)).thenReturn(filas);

        var serie = new RepositorioCotizacionImpl(cotizaciones).resumirPorDia(DESDE, HASTA);

        assertThat(serie).containsExactly(
                new ActividadDiariaCotizacion(DESDE, 2, null, 0),
                new ActividadDiariaCotizacion(HASTA, 5, new BigDecimal("0.125000"), 4));
    }

    @Test
    void lasConsultasPorDiaRechazanRangosInvalidosOMayoresANoventaDias() {
        var repositorio = new RepositorioOrdenImpl(ordenes);
        var limite = DESDE.plusDays(90);

        assertThatThrownBy(() -> repositorio.contarOrdenesCreadasPorDia(null, HASTA))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("El rango de dias debe ser valido y de a lo sumo 90 dias");
        assertThatThrownBy(() -> repositorio.contarOrdenesCreadasPorDia(DESDE, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> repositorio.contarOrdenesCreadasPorDia(HASTA, DESDE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> repositorio.contarOrdenesCreadasPorDia(DESDE, limite))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(repositorio.contarOrdenesCreadasPorDia(DESDE, limite.minusDays(1))).isEmpty();
    }

    @Test
    void lasSeriesYHistorialesDeCotizacionUsanLimitesAbiertosCuandoNoHayFechas() {
        var repositorio = new RepositorioCotizacionImpl(cotizaciones);
        var primera = mock(Cotizacion.class);
        var segunda = mock(Cotizacion.class);
        when(cotizaciones.buscarSeriePorJugador(eq(1L), any(), any(), any())).thenReturn(List.of(segunda, primera));
        when(cotizaciones.buscarPorJugador(eq(1L), any(), any(), any())).thenReturn(new PageImpl<>(List.of(primera)));

        assertThat(repositorio.buscarSeriePorJugador(1L, null, null, 10)).containsExactly(primera, segunda);
        assertThat(repositorio.buscarSeriePorJugador(1L, DESDE, HASTA, 10)).containsExactly(primera, segunda);
        assertThat(repositorio.buscarPorJugador(1L, null, null, Pageable.unpaged())).containsExactly(primera);
        assertThat(repositorio.buscarPorJugador(1L, DESDE, HASTA, Pageable.unpaged())).containsExactly(primera);

        verify(cotizaciones).buscarSeriePorJugador(1L, DESDE.atStartOfDay(), HASTA.plusDays(1).atStartOfDay(),
                PageRequest.of(0, 10));
        verify(cotizaciones).buscarPorJugador(1L, DESDE.atStartOfDay(), HASTA.plusDays(1).atStartOfDay(),
                Pageable.unpaged());
    }

    @Test
    void elRankingMapeaLaProyeccionAlModelo() {
        var fila = mock(CotizacionDAOSQL.RankingProyeccion.class);
        when(fila.getJugadorId()).thenReturn(7L);
        when(fila.getNombre()).thenReturn("Jugador");
        when(fila.getValorActual()).thenReturn(new BigDecimal("150.00"));
        var pagina = new PageImpl<>(List.of(fila));
        when(cotizaciones.buscarRanking(1L, "DEL", "PERFORMANCE_GENERAL", Pageable.unpaged())).thenReturn(pagina);

        var ranking = new RepositorioCotizacionImpl(cotizaciones)
                .buscarRanking(1L, "DEL", "PERFORMANCE_GENERAL", Pageable.unpaged());

        assertThat(ranking.getContent()).singleElement().satisfies(item -> {
            assertThat(item.jugadorId()).isEqualTo(7L);
            assertThat(item.nombre()).isEqualTo("Jugador");
            assertThat(item.valorActual()).isEqualByComparingTo("150.00");
        });
    }

    private static OrdenDAOSQL.OrdenesPorDiaProyeccion filaOrden(Object dia, String tipo, Number cantidad) {
        var fila = mock(OrdenDAOSQL.OrdenesPorDiaProyeccion.class);
        when(fila.getDia()).thenReturn(dia);
        when(fila.getTipo()).thenReturn(tipo);
        when(fila.getCantidad()).thenReturn(cantidad);
        return fila;
    }

    private static TransaccionMercadoDAOSQL.TransaccionesPorDiaProyeccion filaTransaccion(
            LocalDate dia, long cantidad, BigDecimal volumen) {
        var fila = mock(TransaccionMercadoDAOSQL.TransaccionesPorDiaProyeccion.class);
        when(fila.getDia()).thenReturn(dia);
        when(fila.getCantidad()).thenReturn(cantidad);
        when(fila.getVolumen()).thenReturn(volumen);
        return fila;
    }

    private static CotizacionDAOSQL.CotizacionesPorDiaProyeccion filaCotizacion(
            LocalDate dia, long jugadores, Double variacion, Integer conPrevio) {
        var fila = mock(CotizacionDAOSQL.CotizacionesPorDiaProyeccion.class);
        when(fila.getDia()).thenReturn(dia);
        when(fila.getJugadores()).thenReturn(jugadores);
        when(fila.getVariacionPromedio()).thenReturn(variacion);
        when(fila.getConPrevio()).thenReturn(conPrevio);
        return fila;
    }
}
