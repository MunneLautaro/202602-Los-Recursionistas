package unq.losrecursionistas.backend.auditoria;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.slf4j.event.KeyValuePair;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.json.JsonMapper;
import unq.losrecursionistas.backend.controller.AutenticacionController;
import unq.losrecursionistas.backend.controller.CreditosController;
import unq.losrecursionistas.backend.controller.JugadorController;
import unq.losrecursionistas.backend.controller.LigaController;
import unq.losrecursionistas.backend.controller.dto.CredencialesLoginDto;

import java.lang.reflect.Method;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuditoriaWebServiceAspectoTest {

    private static final String ZONA = "America/Argentina/Buenos_Aires";
    private static final String CORRELATION_ID = "correlation-de-prueba";

    private final AuditoriaWebServiceAspecto aspecto =
            new AuditoriaWebServiceAspecto(JsonMapper.builder().build(), ZONA, 2000);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
    private final Logger loggerAuditoria = (Logger) LoggerFactory.getLogger(AuditoriaWebServiceAspecto.NOMBRE_LOGGER);

    @BeforeEach
    void configurar() {
        appender.start();
        loggerAuditoria.addAppender(appender);
    }

    @AfterEach
    void limpiar() {
        loggerAuditoria.detachAppender(appender);
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
        MDC.clear();
    }

    @Test
    void testInvocacionExitosaRegistraTodosLosCampos() throws Throwable {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("juan", null, List.of()));
        RequestContextHolder.setRequestAttributes(
                new ServletRequestAttributes(new MockHttpServletRequest("GET", "/players/7")));
        MDC.put(FiltroCorrelationId.CLAVE_MDC, CORRELATION_ID);
        ProceedingJoinPoint punto = puntoDeUnion(
                JugadorController.class.getMethod("obtenerJugadorPorId", Long.class), new String[]{"id"}, 7L);
        when(punto.proceed()).thenReturn("valor-de-retorno");

        Object resultado = aspecto.auditar(punto);

        ILoggingEvent evento = unicoEvento();
        Map<String, Object> campos = campos(evento);
        assertThat(resultado).isEqualTo("valor-de-retorno");
        assertThat(OffsetDateTime.parse((String) campos.get("timestamp")).getOffset())
                .isEqualTo(ZoneId.of(ZONA).getRules().getOffset(Instant.now()));
        assertThat(campos)
                .containsEntry("usuario", "juan")
                .containsEntry("operacion", "JugadorController.obtenerJugadorPorId")
                .containsEntry("httpMetodo", "GET")
                .containsEntry("uri", "/players/7")
                .containsEntry("parametros", "{\"id\":7}")
                .containsEntry("resultado", AuditoriaWebServiceAspecto.RESULTADO_EXITO)
                .doesNotContainKey("excepcion");
        assertThat((Long) campos.get("tiempoEjecucionMs")).isNotNegative();
        assertThat(evento.getMDCPropertyMap()).containsEntry(FiltroCorrelationId.CLAVE_MDC, CORRELATION_ID);
        assertThat(textoCompleto(evento)).doesNotContain("valor-de-retorno");
    }

    @Test
    void testLoginEnmascaraContrasenaEnParametros() throws Throwable {
        ProceedingJoinPoint punto = puntoDeUnion(
                AutenticacionController.class.getMethod("login", CredencialesLoginDto.class),
                new String[]{"credenciales"}, new CredencialesLoginDto("admin", "ClaveSecreta123"));

        aspecto.auditar(punto);

        ILoggingEvent evento = unicoEvento();
        assertThat(campos(evento)).containsEntry("parametros",
                "{\"credenciales\":{\"nombreUsuario\":\"admin\",\"contrasena\":\"***\"}}");
        assertThat(textoCompleto(evento)).doesNotContain("ClaveSecreta123");
    }

    @Test
    void testParametroUserDetailsSeOmite() throws Throwable {
        UserDetails principal = User.withUsername("juan").password("{bcrypt}hash-de-la-clave").build();
        ProceedingJoinPoint punto = puntoDeUnion(
                CreditosController.class.getMethod("saldo", Long.class, UserDetails.class),
                new String[]{"id", "principal"}, 5L, principal);

        aspecto.auditar(punto);

        ILoggingEvent evento = unicoEvento();
        assertThat(campos(evento)).containsEntry("parametros", "{\"id\":5}");
        assertThat(textoCompleto(evento)).doesNotContain("hash-de-la-clave");
    }

    @Test
    void testUsuarioAnonimoSinAutenticacion() throws Throwable {
        ProceedingJoinPoint punto = puntoDeUnion(LigaController.class.getMethod("obtenerLigas"), new String[]{});

        aspecto.auditar(punto);

        assertThat(campos(unicoEvento()))
                .containsEntry("usuario", AuditoriaWebServiceAspecto.USUARIO_ANONIMO)
                .containsEntry("parametros", "{}");
    }

    @Test
    void testExcepcionDelEndpointRegistraErrorYSePropagaLaMismaInstancia() throws Throwable {
        IllegalStateException excepcion = new IllegalStateException("fallo del endpoint");
        ProceedingJoinPoint punto = puntoDeUnion(
                JugadorController.class.getMethod("obtenerJugadorPorId", Long.class), new String[]{"id"}, 99L);
        when(punto.proceed()).thenThrow(excepcion);

        assertThatThrownBy(() -> aspecto.auditar(punto)).isSameAs(excepcion);

        assertThat(campos(unicoEvento()))
                .containsEntry("resultado", AuditoriaWebServiceAspecto.RESULTADO_ERROR)
                .containsEntry("excepcion", "IllegalStateException");
    }

    private static ProceedingJoinPoint puntoDeUnion(Method metodo, String[] nombres, Object... argumentos) {
        ProceedingJoinPoint punto = mock(ProceedingJoinPoint.class);
        MethodSignature firma = mock(MethodSignature.class);
        when(punto.getSignature()).thenReturn(firma);
        when(punto.getArgs()).thenReturn(argumentos);
        when(firma.getMethod()).thenReturn(metodo);
        when(firma.getParameterNames()).thenReturn(nombres);
        return punto;
    }

    private ILoggingEvent unicoEvento() {
        assertThat(appender.list).hasSize(1);
        return appender.list.getFirst();
    }

    private static Map<String, Object> campos(ILoggingEvent evento) {
        Map<String, Object> campos = new LinkedHashMap<>();
        for (KeyValuePair par : evento.getKeyValuePairs()) {
            campos.put(par.key, par.value);
        }
        return campos;
    }

    private static String textoCompleto(ILoggingEvent evento) {
        return evento.getFormattedMessage() + campos(evento) + evento.getMDCPropertyMap();
    }
}
