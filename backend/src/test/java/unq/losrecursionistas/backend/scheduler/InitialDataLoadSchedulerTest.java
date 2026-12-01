package unq.losrecursionistas.backend.scheduler;

import org.junit.jupiter.api.Test;
import unq.losrecursionistas.backend.model.Jugador;
import unq.losrecursionistas.backend.service.interfaces.JugadorService;
import unq.losrecursionistas.backend.service.interfaces.SincronizacionService;
import unq.losrecursionistas.backend.service.interfaces.WhoscoredBootstrapService;
import unq.losrecursionistas.backend.service.interfaces.CotizacionService;
import unq.losrecursionistas.backend.service.interfaces.LiquidezInicialService;

import java.util.List;

import static org.mockito.Mockito.*;

class InitialDataLoadSchedulerTest {

    @Test
    void ejecutaCargaCompletaConConfiguracionValida() {
        SincronizacionService football = mock(SincronizacionService.class);
        WhoscoredBootstrapService whoscored = mock(WhoscoredBootstrapService.class);
        JugadorService jugadores = mock(JugadorService.class);
        LiquidezInicialService liquidez = mock(LiquidezInicialService.class);
        CotizacionService cotizaciones = mock(CotizacionService.class);
        Jugador jugador = Jugador.builder().id(1L).nombre("Jugador").build();
        when(whoscored.cargaInicialHabilitada()).thenReturn(true);
        when(jugadores.obtenerJugadoresActivos()).thenReturn(List.of(jugador));
        InitialDataLoadScheduler scheduler = new InitialDataLoadScheduler(football, whoscored,
                "real-key", true, jugadores, liquidez, cotizaciones);

        scheduler.cargarDatosIniciales();

        verify(football).sincronizarTodasLasLigas(anyList());
        verify(whoscored).cargarDatosIniciales();
        verify(cotizaciones).recalcular();
        verify(liquidez).inicializar(jugador);
    }

    @Test
    void saltaIntegracionesDeshabilitadasYContinuaTrasErrores() {
        SincronizacionService football = mock(SincronizacionService.class);
        WhoscoredBootstrapService whoscored = mock(WhoscoredBootstrapService.class);
        CotizacionService cotizaciones = mock(CotizacionService.class);
        JugadorService jugadores = mock(JugadorService.class);
        LiquidezInicialService liquidez = mock(LiquidezInicialService.class);
        when(whoscored.cargaInicialHabilitada()).thenReturn(false);
        when(jugadores.obtenerJugadoresActivos()).thenReturn(List.of(
                Jugador.builder().id(1L).nombre("Uno").build()));
        doThrow(new RuntimeException("fallo")).when(cotizaciones).recalcular();
        doThrow(new RuntimeException("fallo")).when(liquidez).inicializar(any());
        InitialDataLoadScheduler scheduler = new InitialDataLoadScheduler(football, whoscored,
                "replace_with_your_football_data_api_key", false, jugadores, liquidez, cotizaciones);

        scheduler.cargarDatosIniciales();

        verifyNoInteractions(football);
        verify(whoscored, never()).cargarDatosIniciales();
        verify(cotizaciones).recalcular();
        verify(liquidez).inicializar(any());
    }
}
