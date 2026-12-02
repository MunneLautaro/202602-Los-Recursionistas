package unq.losrecursionistas.backend.service;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import unq.losrecursionistas.backend.exceptions.ExcepcionEstrategiaEnRecalculo;
import unq.losrecursionistas.backend.exceptions.ExcepcionValidacion;
import unq.losrecursionistas.backend.model.CambioEstrategia;
import unq.losrecursionistas.backend.model.ConfiguracionEstrategia;
import unq.losrecursionistas.backend.model.Usuario;
import unq.losrecursionistas.backend.persistence.repository.interfaces.RepositorioCambioEstrategia;
import unq.losrecursionistas.backend.persistence.repository.interfaces.RepositorioConfiguracionEstrategia;
import unq.losrecursionistas.backend.service.estrategia.CatalogoEstrategias;
import unq.losrecursionistas.backend.service.impl.EstrategiaAdminServiceImpl;
import unq.losrecursionistas.backend.service.interfaces.CotizacionService;
import unq.losrecursionistas.backend.service.interfaces.EstrategiaAdminService.EstrategiaDisponible;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EstrategiaAdminServiceImplTest {

    private static final LocalDateTime MOMENTO = LocalDateTime.of(2020, 1, 15, 12, 0);

    private final RepositorioConfiguracionEstrategia configuracion = mock(RepositorioConfiguracionEstrategia.class);
    private final RepositorioCambioEstrategia cambios = mock(RepositorioCambioEstrategia.class);
    private final CotizacionService cotizaciones = mock(CotizacionService.class);
    private final EstrategiaAdminServiceImpl servicio = new EstrategiaAdminServiceImpl(configuracion, cambios,
            cotizaciones, CatalogoEstrategias.GENERAL);

    @Test
    void consultarSinConfiguracionPersistidaUsaElFallbackYNoInformaCambios() {
        var estado = servicio.consultar();

        assertThat(estado.estrategiaActiva()).isEqualTo(CatalogoEstrategias.GENERAL);
        assertThat(estado.nombreActivo()).isEqualTo("Rendimiento general");
        assertThat(estado.origen()).isEqualTo("CONFIGURACION");
        assertThat(estado.ultimoCambio()).isNull();
        assertThat(estado.estrategias()).extracting(EstrategiaDisponible::codigo)
                .containsExactly(CatalogoEstrategias.GENERAL, CatalogoEstrategias.POR_POSICION);
    }

    @Test
    void consultarConConfiguracionPersistidaInformaElUltimoCambio() {
        when(configuracion.buscar()).thenReturn(new ConfiguracionEstrategia(CatalogoEstrategias.POR_POSICION, MOMENTO));
        when(cambios.ultimo()).thenReturn(new CambioEstrategia(CatalogoEstrategias.GENERAL,
                CatalogoEstrategias.POR_POSICION, "admin", MOMENTO));

        var estado = servicio.consultar();

        assertThat(estado.estrategiaActiva()).isEqualTo(CatalogoEstrategias.POR_POSICION);
        assertThat(estado.origen()).isEqualTo("PERSISTIDA");
        assertThat(estado.ultimoCambio().estrategiaAnterior()).isEqualTo(CatalogoEstrategias.GENERAL);
        assertThat(estado.ultimoCambio().usuarioAdmin()).isEqualTo("admin");
        assertThat(estado.ultimoCambio().timestampCambio()).isEqualTo(MOMENTO);
    }

    @Test
    void cambiarRechazaUsuariosSinRolAdmin() {
        var comun = new Usuario("comun", "clave", 0.0);

        assertThatThrownBy(() -> servicio.cambiar(CatalogoEstrategias.POR_POSICION, comun))
                .isInstanceOf(ExcepcionValidacion.class)
                .hasMessage("El usuario no tiene permisos de administrador");
        assertThatThrownBy(() -> servicio.cambiar(CatalogoEstrategias.POR_POSICION, null))
                .isInstanceOf(ExcepcionValidacion.class);
    }

    @Test
    void cambiarRechazaEstrategiasDesconocidas() {
        var admin = administrador();

        assertThatThrownBy(() -> servicio.cambiar("INEXISTENTE", admin))
                .isInstanceOf(ExcepcionValidacion.class)
                .hasMessage("Estrategia de cotizacion desconocida: INEXISTENTE");
        assertThatThrownBy(() -> servicio.cambiar(null, admin))
                .isInstanceOf(ExcepcionValidacion.class);
    }

    @Test
    void cambiarDuranteUnRecalculoLanzaExcepcionSinPersistir() {
        var admin = administrador();
        when(cotizaciones.estaRecalculoActivo()).thenReturn(true);

        assertThatThrownBy(() -> servicio.cambiar(CatalogoEstrategias.POR_POSICION, admin))
                .isInstanceOf(ExcepcionEstrategiaEnRecalculo.class);
        verify(configuracion, never()).guardar(any());
        verify(cambios, never()).guardar(any());
    }

    @Test
    void cambiarALaMismaEstrategiaNoPersisteNiAplicaCambios() {
        var resultado = servicio.cambiar(" performance_general ", administrador());

        assertThat(resultado.cambioAplicado()).isFalse();
        assertThat(resultado.estrategiaActiva()).isEqualTo(CatalogoEstrategias.GENERAL);
        verify(configuracion, never()).guardar(any());
        verify(cambios, never()).guardar(any());
    }

    @Test
    void cambiarSinConfiguracionPersistidaCreaLaConfiguracionYRegistraElCambio() {
        var resultado = servicio.cambiar(CatalogoEstrategias.POR_POSICION, administrador());

        var configuracionGuardada = ArgumentCaptor.forClass(ConfiguracionEstrategia.class);
        verify(configuracion).guardar(configuracionGuardada.capture());
        assertThat(configuracionGuardada.getValue().getEstrategiaActiva()).isEqualTo(CatalogoEstrategias.POR_POSICION);
        var cambioGuardado = ArgumentCaptor.forClass(CambioEstrategia.class);
        verify(cambios).guardar(cambioGuardado.capture());
        assertThat(cambioGuardado.getValue().getEstrategiaAnterior()).isEqualTo(CatalogoEstrategias.GENERAL);
        assertThat(cambioGuardado.getValue().getUsuarioAdmin()).isEqualTo("admin");
        assertThat(resultado.cambioAplicado()).isTrue();
        assertThat(resultado.nombreActivo()).isEqualTo("Rendimiento por posicion");
    }

    @Test
    void cambiarConConfiguracionPersistidaLaActualiza() {
        var existente = new ConfiguracionEstrategia(CatalogoEstrategias.POR_POSICION, MOMENTO);
        when(configuracion.buscar()).thenReturn(existente);

        var resultado = servicio.cambiar(CatalogoEstrategias.GENERAL, administrador());

        assertThat(existente.getEstrategiaActiva()).isEqualTo(CatalogoEstrategias.GENERAL);
        assertThat(existente.getActualizadoEn()).isAfter(MOMENTO);
        verify(configuracion).guardar(existente);
        assertThat(resultado.cambioAplicado()).isTrue();
    }

    private static Usuario administrador() {
        var admin = new Usuario("admin", "clave", 0.0);
        admin.getAutoridades().add("ROLE_ADMIN");
        return admin;
    }
}
