package unq.losrecursionistas.backend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.SimpleTransactionStatus;
import unq.losrecursionistas.backend.configuration.ConfiguracionCache;
import unq.losrecursionistas.backend.model.ConfiguracionEstrategia;
import unq.losrecursionistas.backend.model.RankingCotizacion;
import unq.losrecursionistas.backend.model.Usuario;
import unq.losrecursionistas.backend.persistence.repository.interfaces.RepositorioCambioEstrategia;
import unq.losrecursionistas.backend.persistence.repository.interfaces.RepositorioConfiguracionEstrategia;
import unq.losrecursionistas.backend.persistence.repository.interfaces.RepositorioCotizacion;
import unq.losrecursionistas.backend.persistence.repository.interfaces.RepositorioEstadisticaPartido;
import unq.losrecursionistas.backend.persistence.repository.interfaces.RepositorioJugador;
import unq.losrecursionistas.backend.service.impl.CotizacionServiceImpl;
import unq.losrecursionistas.backend.service.impl.EstrategiaAdminServiceImpl;
import unq.losrecursionistas.backend.service.interfaces.CotizacionService;
import unq.losrecursionistas.backend.service.interfaces.EstrategiaAdminService;
import unq.losrecursionistas.backend.service.interfaces.EstrategiaCotizacion;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;


@SpringJUnitConfig(RankingCacheTest.Configuracion.class)
class RankingCacheTest {
    private static final String ESTRATEGIA_CONFIGURADA = "PERFORMANCE_GENERAL";
    private static final String OTRA_ESTRATEGIA = "PERFORMANCE_POR_POSICION";
    private static final Page<RankingCotizacion> RANKING = new PageImpl<>(List.of(
            new RankingCotizacion(1L, "Jugador", "Offence", "Equipo", "Liga",
                    BigDecimal.TEN, null, null)));

    @Autowired CotizacionService cotizacionService;
    @Autowired EstrategiaAdminService estrategiaAdminService;
    @Autowired RepositorioCotizacion repositorio;
    @Autowired RepositorioConfiguracionEstrategia configuracion;
    @Autowired RepositorioJugador jugadores;
    @Autowired PlatformTransactionManager transacciones;
    @Autowired CacheManager cacheManager;

    private final AtomicLong entradasAlCommit = new AtomicLong(-1);

    @BeforeEach
    void limpiarCacheYMocks() {
        cacheManager.getCache(CotizacionService.CACHE_RANKING).clear();
        reset(repositorio, configuracion, jugadores, transacciones);
        when(repositorio.buscarRanking(any(), any(), anyString(), any())).thenReturn(RANKING);
        when(transacciones.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        doAnswer(invocacion -> {
            entradasAlCommit.set(entradasEnCache());
            return null;
        }).when(transacciones).commit(any());
    }

    @Test
    void testSegundaConsultaIdenticaNoConsultaElRepositorio() {
        var primera = cotizacionService.ranking(null, null, 0, 12);
        var segunda = cotizacionService.ranking(null, null, 0, 12);

        assertThat(segunda).isSameAs(primera);
        verify(repositorio, times(1)).buscarRanking(any(), any(), anyString(), any());
    }

    @Test
    void testFiltrosDistintosUsanEntradasDistintas() {
        for (int vuelta = 0; vuelta < 2; vuelta++) {
            cotizacionService.ranking(null, null, 0, 12);
            cotizacionService.ranking(14L, null, 0, 12);
            cotizacionService.ranking(null, "Defence", 0, 12);
            cotizacionService.ranking(null, null, 1, 12);
        }

        verify(repositorio, times(4)).buscarRanking(any(), any(), anyString(), any());
        assertThat(entradasEnCache()).isEqualTo(4);
    }

    @Test
    void testRecalcularInvalidaElRanking() {
        when(jugadores.obtenerJugadoresActivos()).thenReturn(List.of());
        cotizacionService.ranking(null, null, 0, 12);

        // recalcular() delega en recalcular(List, ...) sin pasar por el proxy.
        cotizacionService.recalcular();

        assertThat(entradasAlCommit.get())
                .as("la invalidacion ocurre despues del commit del recalculo")
                .isEqualTo(1);
        assertThat(entradasEnCache()).isZero();
        cotizacionService.ranking(null, null, 0, 12);
        verify(repositorio, times(2)).buscarRanking(any(), any(), anyString(), any());
    }

    @Test
    void testCambiarEstrategiaInvalidaElRanking() {
        cotizacionService.ranking(null, null, 0, 12);
        Usuario admin = new Usuario("admin", "clave", 0.0);
        admin.getAutoridades().add("ROLE_ADMIN");

        estrategiaAdminService.cambiar(OTRA_ESTRATEGIA, admin);
        when(configuracion.buscar()).thenReturn(new ConfiguracionEstrategia(OTRA_ESTRATEGIA, LocalDateTime.now()));
        cotizacionService.ranking(null, null, 0, 12);

        verify(repositorio, times(2)).buscarRanking(any(), any(), anyString(), any());
        verify(repositorio).buscarRanking(any(), any(), eq(ESTRATEGIA_CONFIGURADA), any());
        verify(repositorio).buscarRanking(any(), any(), eq(OTRA_ESTRATEGIA), any());
    }

    private long entradasEnCache() {
        var nativa = (com.github.benmanes.caffeine.cache.Cache<?, ?>)
                cacheManager.getCache(CotizacionService.CACHE_RANKING).getNativeCache();
        return nativa.asMap().size();
    }

    @Configuration
    @Import(ConfiguracionCache.class)
    @EnableTransactionManagement
    static class Configuracion {
        @Bean
        CacheManager cacheManager() {
            var manager = new CaffeineCacheManager(CotizacionService.CACHE_RANKING);
            manager.setCacheSpecification("maximumSize=500,expireAfterWrite=10m,recordStats");
            return manager;
        }

        @Bean
        PlatformTransactionManager transactionManager() {
            return mock(PlatformTransactionManager.class);
        }

        @Bean
        RepositorioCotizacion repositorioCotizacion() {
            return mock(RepositorioCotizacion.class);
        }

        @Bean
        RepositorioConfiguracionEstrategia repositorioConfiguracionEstrategia() {
            return mock(RepositorioConfiguracionEstrategia.class);
        }

        @Bean
        RepositorioJugador repositorioJugador() {
            return mock(RepositorioJugador.class);
        }

        @Bean
        CotizacionService cotizacionService(RepositorioJugador jugadores, RepositorioCotizacion cotizaciones,
                                            RepositorioConfiguracionEstrategia configuracion) {
            return new CotizacionServiceImpl(jugadores, mock(RepositorioEstadisticaPartido.class), cotizaciones,
                    Map.of(ESTRATEGIA_CONFIGURADA, mock(EstrategiaCotizacion.class)), configuracion,
                    ESTRATEGIA_CONFIGURADA, 7, BigDecimal.TEN, BigDecimal.ONE);
        }

        @Bean
        EstrategiaAdminService estrategiaAdminService(RepositorioConfiguracionEstrategia configuracion,
                                                      CotizacionService cotizacionService) {
            return new EstrategiaAdminServiceImpl(configuracion, mock(RepositorioCambioEstrategia.class),
                    cotizacionService, ESTRATEGIA_CONFIGURADA);
        }
    }
}
