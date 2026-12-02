package unq.losrecursionistas.backend.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import unq.losrecursionistas.backend.exceptions.ExcepcionRecursoNoEncontrado;
import unq.losrecursionistas.backend.exceptions.ExcepcionValidacion;
import unq.losrecursionistas.backend.model.ConfiguracionEstrategia;
import unq.losrecursionistas.backend.model.Cotizacion;
import unq.losrecursionistas.backend.model.EstadisticaPartido;
import unq.losrecursionistas.backend.model.Jugador;
import unq.losrecursionistas.backend.model.RankingCotizacion;
import unq.losrecursionistas.backend.persistence.repository.interfaces.RepositorioConfiguracionEstrategia;
import unq.losrecursionistas.backend.persistence.repository.interfaces.RepositorioCotizacion;
import unq.losrecursionistas.backend.persistence.repository.interfaces.RepositorioEstadisticaPartido;
import unq.losrecursionistas.backend.persistence.repository.interfaces.RepositorioJugador;
import unq.losrecursionistas.backend.service.impl.CotizacionServiceImpl;
import unq.losrecursionistas.backend.service.interfaces.EstrategiaCotizacion;
import unq.losrecursionistas.backend.service.interfaces.MetricasNegocio;

import java.math.BigDecimal;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CotizacionServiceImplTest {
    @Mock RepositorioJugador jugadores;
    @Mock RepositorioEstadisticaPartido estadisticas;
    @Mock RepositorioCotizacion cotizaciones;
    @Mock RepositorioConfiguracionEstrategia configuracionEstrategia;
    @Mock EstrategiaCotizacion estrategia;

    @Test
    void procesaJugadorActivoConIdYEstadisticas() {
        var jugador = Jugador.builder().id(1L).idWhoscored(9L).activo(true).posicion("Delantero").build();
        var stat = EstadisticaPartido.builder().jugador(jugador).fechaPartido(LocalDate.of(2026, 10, 20))
                .goles(2).minutos(90).build();
        when(jugadores.obtenerJugadoresActivos()).thenReturn(List.of(jugador));
        when(estadisticas.buscarPorJugadorYRango(eq(1L), any(), any())).thenReturn(List.of(stat));
        when(estrategia.calcular(any(), any(), any(), any())).thenReturn(new BigDecimal("100.00"));
        var service = new CotizacionServiceImpl(jugadores, estadisticas, cotizaciones,
                Map.of("PERFORMANCE_GENERAL", estrategia), "PERFORMANCE_GENERAL", 7,
                BigDecimal.TEN, BigDecimal.ONE);

        service.recalcular();

        verify(cotizaciones).guardar(any(Cotizacion.class));
        verify(estrategia).calcular(any(), eq("Delantero"), anyMap(), any());
    }

    @Test
    void testRecalculoExitosoRegistraCotizadasYVariacionPromedioSinContarJugadoresSinPrevio() {
        MetricasNegocio metricas = mock(MetricasNegocio.class);
        var j1 = jugadorConPosicion(1L, "Delantero");
        var j2 = jugadorConPosicion(2L, "Defensor");
        var j3 = jugadorConPosicion(3L, "Mediocampista");
        prepararEstadisticas(List.of(j1, j2, j3));
        when(estrategia.calcular(any(), eq("Delantero"), anyMap(), any())).thenReturn(new BigDecimal("110.00"));
        when(estrategia.calcular(any(), eq("Defensor"), anyMap(), any())).thenReturn(new BigDecimal("130.00"));
        when(estrategia.calcular(any(), eq("Mediocampista"), anyMap(), any())).thenReturn(new BigDecimal("50.00"));
        when(cotizaciones.vigente(1L)).thenReturn(cotizacionPrevia(j1, "100.00"));
        when(cotizaciones.vigente(2L)).thenReturn(cotizacionPrevia(j2, "100.00"));
        when(cotizaciones.vigente(3L)).thenReturn(null);

        servicioConMetricas(metricas, "PERFORMANCE_GENERAL").recalcular();

        var resultado = capturarRecalculo(metricas);
        assertTrue(resultado.exitoso());
        assertEquals(3, resultado.jugadoresCotizados());
        assertEquals(0, new BigDecimal("0.20").compareTo(resultado.variacionPromedio()));
        assertNotNull(resultado.duracion());
    }

    @Test
    void testEstrategiaInexistenteRegistraRecalculoFallidoYRelanza() {
        MetricasNegocio metricas = mock(MetricasNegocio.class);
        var service = servicioConMetricas(metricas, "INEXISTENTE");
        List<Jugador> sinJugadores = List.of();
        var hoy = LocalDate.now();

        assertThrows(ExcepcionValidacion.class, () -> service.recalcular(sinJugadores, hoy, hoy));

        var resultado = capturarRecalculo(metricas);
        assertFalse(resultado.exitoso());
        assertEquals(0, resultado.jugadoresCotizados());
        assertNull(resultado.variacionPromedio());
    }

    @Test
    void testJugadorConCalculoFallidoNoCuentaComoCotizado() {
        MetricasNegocio metricas = mock(MetricasNegocio.class);
        var j1 = jugadorConPosicion(1L, "Delantero");
        var j2 = jugadorConPosicion(2L, "Arquero");
        prepararEstadisticas(List.of(j1, j2));
        when(estrategia.calcular(any(), eq("Delantero"), anyMap(), any())).thenReturn(new BigDecimal("90.00"));
        when(estrategia.calcular(any(), eq("Arquero"), anyMap(), any())).thenThrow(new IllegalStateException("sin datos"));

        servicioConMetricas(metricas, "PERFORMANCE_GENERAL").recalcular();

        var resultado = capturarRecalculo(metricas);
        assertTrue(resultado.exitoso());
        assertEquals(1, resultado.jugadoresCotizados());
        assertNull(resultado.variacionPromedio());
    }

    private CotizacionServiceImpl servicioConMetricas(MetricasNegocio metricas, String estrategiaActiva) {
        return new CotizacionServiceImpl(jugadores, estadisticas, cotizaciones,
                Map.of("PERFORMANCE_GENERAL", estrategia), null, estrategiaActiva, 7,
                BigDecimal.TEN, BigDecimal.ONE, metricas);
    }

    private static Jugador jugadorConPosicion(long id, String posicion) {
        return Jugador.builder().id(id).idWhoscored(100 + id).activo(true).posicion(posicion).build();
    }

    private void prepararEstadisticas(List<Jugador> lista) {
        when(jugadores.obtenerJugadoresActivos()).thenReturn(lista);
        for (Jugador jugador : lista) {
            var stat = EstadisticaPartido.builder().jugador(jugador).fechaPartido(LocalDate.of(2026, 10, 20))
                    .goles(1).minutos(90).build();
            when(estadisticas.buscarPorJugadorYRango(eq(jugador.getId()), any(), any())).thenReturn(List.of(stat));
        }
    }

    private static Cotizacion cotizacionPrevia(Jugador jugador, String valor) {
        return Cotizacion.crear(jugador, new BigDecimal(valor), LocalDateTime.of(2026, 11, 1, 10, 0),
                "PERFORMANCE_GENERAL", LocalDate.of(2026, 10, 25), LocalDate.of(2026, 11, 1));
    }

    private static MetricasNegocio.ResultadoRecalculo capturarRecalculo(MetricasNegocio metricas) {
        ArgumentCaptor<MetricasNegocio.ResultadoRecalculo> captor =
                ArgumentCaptor.forClass(MetricasNegocio.ResultadoRecalculo.class);
        verify(metricas).registrarRecalculo(captor.capture());
        return captor.getValue();
    }

    @Test
    void omiteJugadorSinIdWhoscored() {
        var jugador = Jugador.builder().id(1L).activo(true).build();
        when(jugadores.obtenerJugadoresActivos()).thenReturn(List.of(jugador));
        var service = new CotizacionServiceImpl(jugadores, estadisticas, cotizaciones,
                Map.of("PERFORMANCE_GENERAL", estrategia), "PERFORMANCE_GENERAL", 7,
                BigDecimal.TEN, BigDecimal.ONE);

        service.recalcular();

        verifyNoInteractions(estadisticas, cotizaciones, estrategia);
    }

    @Test
    void serieDevuelvePuntosEnOrdenCronologicoConTopeDePuntos() {
        var jugador = Jugador.builder().id(1L).activo(true).build();
        var desde = LocalDate.of(2026, 10, 1);
        var hasta = LocalDate.of(2026, 10, 31);
        var primera = Cotizacion.crear(jugador, new BigDecimal("100"),
                LocalDateTime.of(2026, 10, 5, 3, 0), "PERFORMANCE_GENERAL", desde, desde.plusDays(4));
        var segunda = Cotizacion.crear(jugador, new BigDecimal("120.555"),
                LocalDateTime.of(2026, 10, 12, 3, 0), "PERFORMANCE_GENERAL", desde, desde.plusDays(11));
        when(jugadores.existe(1L)).thenReturn(true);
        when(cotizaciones.buscarSeriePorJugador(1L, desde, hasta, CotizacionServiceImpl.MAX_PUNTOS_SERIE))
                .thenReturn(List.of(primera, segunda));

        var serie = nuevoServicio().serie(1L, desde, hasta);

        assertEquals(2, serie.size());
        assertEquals(LocalDateTime.of(2026, 10, 5, 3, 0), serie.get(0).getTimestampCalculo());
        assertEquals(new BigDecimal("100.00"), serie.get(0).getValor());
        assertEquals(new BigDecimal("120.56"), serie.get(1).getValor());
        assertEquals("PERFORMANCE_GENERAL", serie.get(1).getEstrategiaUsada());
    }

    @Test
    void serieRechazaRangoInvertidoSinConsultarRepositorio() {
        var servicio = nuevoServicio();
        var desdePosterior = LocalDate.of(2026, 10, 31);
        var hastaAnterior = LocalDate.of(2026, 10, 1);

        assertThrows(ExcepcionValidacion.class, () -> servicio.serie(1L, desdePosterior, hastaAnterior));
        verifyNoInteractions(jugadores, cotizaciones);
    }

    @Test
    void serieDeJugadorInexistenteLanzaRecursoNoEncontrado() {
        when(jugadores.existe(99L)).thenReturn(false);
        var servicio = nuevoServicio();

        assertThrows(ExcepcionRecursoNoEncontrado.class, () -> servicio.serie(99L, null, null));
        verifyNoInteractions(cotizaciones);
    }

    @Test
    void serieSinCotizacionesDevuelveListaVacia() {
        when(jugadores.existe(1L)).thenReturn(true);
        when(cotizaciones.buscarSeriePorJugador(eq(1L), isNull(), isNull(), anyInt())).thenReturn(List.of());

        assertTrue(nuevoServicio().serie(1L, null, null).isEmpty());
    }

    @Test
    void comparaSeriesDeDosJugadoresYConservaSuOrden() {
        var desde = LocalDate.of(2026, 11, 1);
        var hasta = LocalDate.of(2026, 11, 30);
        var primerJugador = Jugador.builder().id(1L).build();
        var segundoJugador = Jugador.builder().id(2L).build();
        var primeraCotizacion = cotizacionPrevia(primerJugador, "100.00");
        var segundaCotizacion = cotizacionPrevia(segundoJugador, "125.00");
        when(jugadores.existe(1L)).thenReturn(true);
        when(jugadores.existe(2L)).thenReturn(true);
        when(cotizaciones.buscarSeriePorJugador(1L, desde, hasta, CotizacionServiceImpl.MAX_PUNTOS_SERIE))
                .thenReturn(List.of(primeraCotizacion));
        when(cotizaciones.buscarSeriePorJugador(2L, desde, hasta, CotizacionServiceImpl.MAX_PUNTOS_SERIE))
                .thenReturn(List.of(segundaCotizacion));

        var resultado = nuevoServicio().compararSeries(List.of(1L, 2L), desde, hasta);

        assertThat(resultado.keySet()).containsExactly(1L, 2L);
        assertThat(resultado.get(1L)).containsExactly(primeraCotizacion);
        assertThat(resultado.get(2L)).containsExactly(segundaCotizacion);
    }

    @Test
    void comparaSeriesYPermiteJugadoresSinCotizaciones() {
        var desde = LocalDate.of(2026, 11, 1);
        var hasta = LocalDate.of(2026, 11, 30);
        when(jugadores.existe(1L)).thenReturn(true);
        when(jugadores.existe(2L)).thenReturn(true);
        when(cotizaciones.buscarSeriePorJugador(1L, desde, hasta, CotizacionServiceImpl.MAX_PUNTOS_SERIE))
                .thenReturn(List.of());
        when(cotizaciones.buscarSeriePorJugador(2L, desde, hasta, CotizacionServiceImpl.MAX_PUNTOS_SERIE))
                .thenReturn(List.of());

        var resultado = nuevoServicio().compararSeries(List.of(1L, 2L), desde, hasta);

        assertThat(resultado).containsKeys(1L, 2L);
        assertThat(resultado.get(1L)).isEmpty();
        assertThat(resultado.get(2L)).isEmpty();
    }

    @Test
    void rechazaCantidadInvalidaDeJugadoresSinConsultarRepositorios() {
        var servicio = nuevoServicio();
        var desde = LocalDate.of(2026, 11, 1);
        var hasta = LocalDate.of(2026, 11, 30);
        var unJugador = List.of(1L);
        var cuatroJugadores = List.of(1L, 2L, 3L, 4L);
        var jugadoresDuplicados = List.of(1L, 1L);
        var jugadorNulo = java.util.Arrays.asList(1L, null);

        assertThatThrownBy(() -> servicio.compararSeries(unJugador, desde, hasta))
                .isInstanceOf(ExcepcionValidacion.class);
        assertThatThrownBy(() -> servicio.compararSeries(cuatroJugadores, desde, hasta))
                .isInstanceOf(ExcepcionValidacion.class);
        assertThatThrownBy(() -> servicio.compararSeries(jugadoresDuplicados, desde, hasta))
                .isInstanceOf(ExcepcionValidacion.class);
        assertThatThrownBy(() -> servicio.compararSeries(null, desde, hasta))
                .isInstanceOf(ExcepcionValidacion.class);
        assertThatThrownBy(() -> servicio.compararSeries(jugadorNulo, desde, hasta))
                .isInstanceOf(ExcepcionValidacion.class);
        verifyNoInteractions(jugadores, cotizaciones);
    }

    @Test
    void rechazaRangoInvalidoODeMasDeNoventaDiasSinConsultarRepositorios() {
        var servicio = nuevoServicio();
        var desde = LocalDate.of(2026, 1, 1);
        var hasta = LocalDate.of(2026, 4, 1);
        var idsJugadores = List.of(1L, 2L);

        assertThatThrownBy(() -> servicio.compararSeries(idsJugadores, desde, hasta))
                .isInstanceOf(ExcepcionValidacion.class);
        assertThatThrownBy(() -> servicio.compararSeries(idsJugadores, hasta, desde))
                .isInstanceOf(ExcepcionValidacion.class);
        assertThatThrownBy(() -> servicio.compararSeries(idsJugadores, null, hasta))
                .isInstanceOf(ExcepcionValidacion.class);
        assertThatThrownBy(() -> servicio.compararSeries(idsJugadores, desde, null))
                .isInstanceOf(ExcepcionValidacion.class);
        verifyNoInteractions(jugadores, cotizaciones);
    }

    @Test
    void compararSeriesDeJugadorInexistenteLanzaRecursoNoEncontrado() {
        when(jugadores.existe(99L)).thenReturn(false);
        var servicio = nuevoServicio();
        var idsJugadores = List.of(99L, 2L);
        var desde = LocalDate.of(2026, 11, 1);
        var hasta = LocalDate.of(2026, 11, 30);

        assertThatThrownBy(() -> servicio.compararSeries(idsJugadores, desde, hasta))
                .isInstanceOf(ExcepcionRecursoNoEncontrado.class);
        verify(cotizaciones, never()).buscarSeriePorJugador(anyLong(), any(), any(), anyInt());
    }

    private CotizacionServiceImpl nuevoServicio() {
        return new CotizacionServiceImpl(jugadores, estadisticas, cotizaciones,
                Map.of("PERFORMANCE_GENERAL", estrategia), "PERFORMANCE_GENERAL", 7,
                BigDecimal.TEN, BigDecimal.ONE);
    }

    @Test
    void recalculaConRangoExplicitoYOmiteDatosVacios() {
        var jugador = Jugador.builder().id(1L).idWhoscored(9L).activo(true).build();
        when(jugadores.obtenerJugadoresActivos()).thenReturn(List.of(jugador));
        when(estadisticas.buscarPorJugadorYRango(eq(1L), any(), any())).thenReturn(List.of());
        var service = crearServicio(Map.of("PERFORMANCE_GENERAL", estrategia), "PERFORMANCE_GENERAL",
                BigDecimal.TEN, BigDecimal.ONE);

        service.recalcular(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 7));

        verify(estadisticas).buscarPorJugadorYRango(1L, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 7));
        verifyNoInteractions(cotizaciones, estrategia);
    }

    @Test
    void rechazaConfiguracionInvalidaDeRecalculo() {
        var service = crearServicio(Map.of(), "INEXISTENTE", BigDecimal.TEN, BigDecimal.ONE);
        var inicioInvalido = LocalDate.of(2026, 1, 2);
        var finInvalido = LocalDate.of(2026, 1, 1);
        List<Jugador> jugadoresVacios = List.of();

        assertThatThrownBy(() -> service.recalcular(jugadoresVacios, inicioInvalido, finInvalido))
                .isInstanceOf(ExcepcionValidacion.class);
        var servicioConEstrategia = crearServicio(Map.of("PERFORMANCE_GENERAL", estrategia),
                "PERFORMANCE_GENERAL", BigDecimal.TEN, BigDecimal.ONE);
        var fechaFin = LocalDate.of(2026, 1, 1);
        assertThatThrownBy(() -> servicioConEstrategia.recalcular(jugadoresVacios, null, fechaFin))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void continuaTrasErrorDeLaEstrategia() {
        var jugador = Jugador.builder().id(1L).idWhoscored(9L).activo(true).build();
        var stat = EstadisticaPartido.builder().jugador(jugador).goles(1).rating(BigDecimal.TEN).build();
        when(estadisticas.buscarPorJugadorYRango(eq(1L), any(), any())).thenReturn(List.of(stat));
        when(estrategia.calcular(any(), any(), any(), any())).thenThrow(new IllegalArgumentException("fallo"));
        var service = crearServicio(Map.of("performance_general", estrategia), "PERFORMANCE_GENERAL",
                BigDecimal.TEN, BigDecimal.ONE);

        service.recalcular(List.of(jugador), LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 7));

        verify(cotizaciones, never()).guardar(any());
    }

    @Test
    void resuelveElCodigoConfiguradoContraElNombreDelBeanEnCamelCase() {
        var jugador = Jugador.builder().id(1L).idWhoscored(9L).activo(true).build();
        var stat = EstadisticaPartido.builder().jugador(jugador).goles(1).rating(BigDecimal.TEN).build();
        when(estadisticas.buscarPorJugadorYRango(eq(1L), any(), any())).thenReturn(List.of(stat));
        when(estrategia.calcular(any(), any(), any(), any())).thenReturn(new BigDecimal("150.00"));
        var service = crearServicio(Map.of("performancePorPosicion", estrategia), "PERFORMANCE_POR_POSICION",
                BigDecimal.TEN, BigDecimal.ONE);

        service.recalcular(List.of(jugador), LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 7));

        verify(cotizaciones).guardar(any(Cotizacion.class));
    }

    @Test
    void creaCotizacionInicialSoloSiNoExiste() {
        var jugador = Jugador.builder().id(1L).activo(true).nombre("Jugador").build();
        var service = crearServicio(Map.of(), "PERFORMANCE_GENERAL", BigDecimal.ZERO, BigDecimal.ONE);
        when(cotizaciones.vigente(1L)).thenReturn(null);

        service.asegurarCotizacionInicial(jugador);

        verify(cotizaciones).guardar(any(Cotizacion.class));
        service.asegurarCotizacionInicial(null);
        service.asegurarCotizacionInicial(Jugador.builder().id(2L).activo(false).build());
        verify(cotizaciones, never()).vigente(2L);
    }

    @Test
    void noCreaCotizacionInicialSiYaExiste() {
        var jugador = Jugador.builder().id(1L).activo(true).build();
        when(cotizaciones.vigente(1L)).thenReturn(Cotizacion.crear(jugador, BigDecimal.TEN,
                LocalDate.now().atStartOfDay(), "TEST", LocalDate.now(), LocalDate.now()));
        var service = crearServicio(Map.of(), "PERFORMANCE_GENERAL", BigDecimal.TEN, BigDecimal.ONE);

        service.asegurarCotizacionInicial(jugador);

        verify(cotizaciones, never()).guardar(any());
    }

    @Test
    void consultaHistorialYValidaSusParametros() {
        var jugador = Jugador.builder().id(1L).nombre("Jugador").build();
        when(jugadores.existe(1L)).thenReturn(true);
        when(cotizaciones.buscarPorJugador(eq(1L), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(Cotizacion.crear(jugador, BigDecimal.TEN,
                        LocalDate.now().atStartOfDay(), "TEST", LocalDate.now(), LocalDate.now()))));
        var service = crearServicio(Map.of(), "PERFORMANCE_GENERAL", BigDecimal.TEN, BigDecimal.ONE);

        assertThat(service.historial(1L, null, null, 0, 10)).hasSize(1);
        var fechaInicioInvalida = LocalDate.of(2026, 2, 1);
        var fechaFinInvalida = LocalDate.of(2026, 1, 1);
        assertThatThrownBy(() -> service.historial(1L, fechaInicioInvalida,
                fechaFinInvalida, 0, 10)).isInstanceOf(ExcepcionValidacion.class);
        assertThatThrownBy(() -> service.historial(1L, null, null, -1, 10))
                .isInstanceOf(ExcepcionValidacion.class);
        when(jugadores.existe(99L)).thenReturn(false);
        assertThatThrownBy(() -> service.historial(99L, null, null, 0, 10))
                .isInstanceOf(ExcepcionRecursoNoEncontrado.class);
    }

    @Test
    void transformaRankingYNormalizaLaPosicion() {
        var fila = new RankingCotizacion(1L, "Jugador", "Delantero", null, null, null, null, null);
        when(cotizaciones.buscarRanking(eq(2L), eq("delantero"), eq("PERFORMANCE_GENERAL"), any()))
                .thenReturn(new PageImpl<>(List.of(fila)));
        var service = crearServicio(Map.of(), "PERFORMANCE_GENERAL", BigDecimal.TEN, BigDecimal.ONE);

        assertThat(service.ranking(2L, " Delantéro ", 0, 10)).hasSize(1);
        verify(cotizaciones).buscarRanking(eq(2L), eq("delantero"), eq("PERFORMANCE_GENERAL"), any());
    }

    @Test
    void rankingUsaLaEstrategiaPersistidaAunqueDifieraDeLaConfigurada() {
        when(configuracionEstrategia.buscar()).thenReturn(
                new ConfiguracionEstrategia("PERFORMANCE_POR_POSICION", LocalDateTime.now()));
        when(cotizaciones.buscarRanking(any(), any(), any(), any())).thenReturn(Page.empty());
        var service = crearServicioConConfiguracion("PERFORMANCE_GENERAL");

        service.ranking(null, null, 0, 10);

        verify(cotizaciones).buscarRanking(isNull(), isNull(), eq("PERFORMANCE_POR_POSICION"),
                eq(PageRequest.of(0, 10)));
    }

    @Test
    void rankingSinEstrategiaPersistidaUsaLaConfigurada() {
        when(configuracionEstrategia.buscar()).thenReturn(null);
        when(cotizaciones.buscarRanking(any(), any(), any(), any())).thenReturn(Page.empty());
        var service = crearServicioConConfiguracion("PERFORMANCE_GENERAL");

        service.ranking(null, null, 0, 10);

        verify(cotizaciones).buscarRanking(isNull(), isNull(), eq("PERFORMANCE_GENERAL"),
                eq(PageRequest.of(0, 10)));
    }

    @Test
    void controlaReservaDeRecalculo() {
        var service = crearServicio(Map.of(), "PERFORMANCE_GENERAL", BigDecimal.TEN, BigDecimal.ONE);

        assertThat(service.reservarRecalculo()).isTrue();
        assertThat(service.reservarRecalculo()).isFalse();
        service.liberarRecalculo();
        assertThat(service.reservarRecalculo()).isTrue();
    }

    private CotizacionServiceImpl crearServicio(Map<String, EstrategiaCotizacion> estrategias,
                                                 String estrategiaActiva, BigDecimal valorBase,
                                                 BigDecimal factorEscala) {
        return new CotizacionServiceImpl(jugadores, estadisticas, cotizaciones, estrategias,
                estrategiaActiva, 7, valorBase, factorEscala);
    }

    private CotizacionServiceImpl crearServicioConConfiguracion(String estrategiaConfigurada) {
        return new CotizacionServiceImpl(jugadores, estadisticas, cotizaciones, Map.of(),
                configuracionEstrategia, estrategiaConfigurada, 7, BigDecimal.TEN, BigDecimal.ONE);
    }
}
