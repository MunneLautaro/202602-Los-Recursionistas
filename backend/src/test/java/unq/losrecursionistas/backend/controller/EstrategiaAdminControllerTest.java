package unq.losrecursionistas.backend.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import unq.losrecursionistas.backend.controller.dto.estrategia.CambiarEstrategiaRequest;
import unq.losrecursionistas.backend.controller.dto.estrategia.EstrategiaDisponibleResponse;
import unq.losrecursionistas.backend.model.Usuario;
import unq.losrecursionistas.backend.service.interfaces.EstrategiaAdminService;
import unq.losrecursionistas.backend.service.interfaces.EstrategiaAdminService.EstadoEstrategiaCotizacion;
import unq.losrecursionistas.backend.service.interfaces.EstrategiaAdminService.EstrategiaDisponible;
import unq.losrecursionistas.backend.service.interfaces.EstrategiaAdminService.ResultadoCambioEstrategia;
import unq.losrecursionistas.backend.service.interfaces.EstrategiaAdminService.UltimoCambio;
import unq.losrecursionistas.backend.service.interfaces.UsuarioService;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EstrategiaAdminControllerTest {

    private static final String GENERAL = "PERFORMANCE_GENERAL";
    private static final String POR_POSICION = "PERFORMANCE_POR_POSICION";
    private static final LocalDateTime MOMENTO = LocalDateTime.of(2026, 7, 10, 9, 30);

    private final EstrategiaAdminService servicio = mock(EstrategiaAdminService.class);
    private final UsuarioService usuarios = mock(UsuarioService.class);
    private final EstrategiaAdminController controller = new EstrategiaAdminController(servicio, usuarios);

    @Test
    void consultarSinCambiosPreviosDevuelveUltimoCambioNulo() {
        when(servicio.consultar()).thenReturn(estado(null));

        var respuesta = controller.consultar();

        assertThat(respuesta.estrategiaActiva()).isEqualTo(GENERAL);
        assertThat(respuesta.origen()).isEqualTo("CONFIGURACION");
        assertThat(respuesta.estrategias()).extracting(EstrategiaDisponibleResponse::codigo)
                .containsExactly(GENERAL, POR_POSICION);
        assertThat(respuesta.ultimoCambio()).isNull();
    }

    @Test
    void consultarConvierteElUltimoCambioAHoraDeArgentina() {
        when(servicio.consultar()).thenReturn(estado(new UltimoCambio(POR_POSICION, GENERAL, "admin", MOMENTO)));

        var cambio = controller.consultar().ultimoCambio();

        assertThat(cambio.estrategiaAnterior()).isEqualTo(POR_POSICION);
        assertThat(cambio.usuarioAdmin()).isEqualTo("admin");
        assertThat(cambio.timestampCambio().toLocalDateTime()).isEqualTo(MOMENTO);
        assertThat(cambio.timestampCambio().getOffset()).isEqualTo(ZoneOffset.ofHours(-3));
    }

    @Test
    void cambiarDelegaConElUsuarioAutenticadoYDevuelveElResultado() {
        Usuario admin = new Usuario("admin", "clave", 0.0);
        UserDetails principal = User.withUsername("admin").password("x").authorities("ROLE_ADMIN").build();
        when(usuarios.buscarPorNombreUsuario("admin")).thenReturn(admin);
        when(servicio.cambiar(POR_POSICION, admin)).thenReturn(new ResultadoCambioEstrategia(
                "Estrategia activa cambiada correctamente.", POR_POSICION, "Rendimiento por posicion", true,
                new UltimoCambio(GENERAL, POR_POSICION, "admin", MOMENTO)));

        var respuesta = controller.cambiar(new CambiarEstrategiaRequest(POR_POSICION), principal);

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.OK);
        var cuerpo = respuesta.getBody();
        assertThat(cuerpo).isNotNull();
        assertThat(cuerpo.estrategiaActiva()).isEqualTo(POR_POSICION);
        assertThat(cuerpo.cambioAplicado()).isTrue();
        assertThat(cuerpo.ultimoCambio().estrategiaNueva()).isEqualTo(POR_POSICION);
    }

    private static EstadoEstrategiaCotizacion estado(UltimoCambio ultimoCambio) {
        return new EstadoEstrategiaCotizacion(GENERAL, "Rendimiento general", "Pesos generales",
                List.of(new EstrategiaDisponible(GENERAL, "Rendimiento general", "Pesos generales"),
                        new EstrategiaDisponible(POR_POSICION, "Rendimiento por posicion", "Pesos por posicion")),
                "CONFIGURACION", ultimoCambio);
    }
}
