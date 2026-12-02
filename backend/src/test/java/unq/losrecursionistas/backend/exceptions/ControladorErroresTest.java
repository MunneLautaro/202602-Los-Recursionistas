package unq.losrecursionistas.backend.exceptions;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.http.HttpStatus;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ControladorErroresTest {

    private final ControladorErrores controlador = new ControladorErrores();

    @Mock
    private BindingResult bindingResult;

    @Test
    void manejaLasExcepcionesDeDominio() {
        assertThat(controlador.manejarValidacion(new ExcepcionValidacion("invalido")).getStatusCode().value())
                .isEqualTo(400);
        assertThat(controlador.manejarDominio(new ExcepcionDominio("dominio")).getStatusCode().value())
                .isEqualTo(422);
        assertThat(controlador.manejarRecursoNoEncontrado(new ExcepcionRecursoNoEncontrado("no")).getStatusCode().value())
                .isEqualTo(404);
        assertThat(controlador.manejarCotizacionActiva(new ExcepcionCotizacionActiva()).getStatusCode().value())
                .isEqualTo(409);
    }

    @Test
    void manejaArgumentosInvalidosConDetalleDeCampos() {
        MethodArgumentNotValidException exception = mock(MethodArgumentNotValidException.class);
        when(exception.getBindingResult()).thenReturn(bindingResult);
        when(bindingResult.getFieldErrors()).thenReturn(
                java.util.List.of(new FieldError("request", "monto", "debe ser positivo")));

        RespuestaError error = (RespuestaError) controlador.handleMethodArgumentNotValid(
                exception, new HttpHeaders(), HttpStatus.BAD_REQUEST, null).getBody();

        assertThat(error).isNotNull();
        assertThat(error.detalle()).isEqualTo("monto: debe ser positivo");
    }

    @Test
    void usaErroresGlobalesCuandoNoHayErroresDeCampos() {
        MethodArgumentNotValidException exception = mock(MethodArgumentNotValidException.class);
        when(exception.getBindingResult()).thenReturn(bindingResult);
        when(bindingResult.getFieldErrors()).thenReturn(java.util.List.of());
        when(bindingResult.getAllErrors()).thenReturn(
                java.util.List.of(new ObjectError("request", "argumento invalido")));

        RespuestaError error = (RespuestaError) controlador.handleMethodArgumentNotValid(
                exception, new HttpHeaders(), HttpStatus.BAD_REQUEST, null).getBody();

        assertThat(error).isNotNull();
        assertThat(error.detalle()).isEqualTo("argumento invalido");
    }

    @Test
    void ocultaDetallesInternosEnErroresNoControlados() {
        Exception exception = new Exception(null, new IllegalStateException("detalle interno"));

        var respuesta = controlador.manejarErrorNoControlado(exception);
        RespuestaError error = (RespuestaError) respuesta.getBody();

        assertThat(respuesta.getStatusCode().value()).isEqualTo(500);
        assertThat(error).isNotNull();
        assertThat(error.mensaje()).isEqualTo("Ocurrio un error inesperado");
        assertThat(error.detalle()).doesNotContain("detalle interno");
    }

    @Test
    void conservaMensajeDeArgumentoIlegal() {
        var respuesta = controlador.manejarArgumentoIlegal(new IllegalArgumentException("mensaje original"));
        RespuestaError error = (RespuestaError) respuesta.getBody();

        assertThat(respuesta.getStatusCode().value()).isEqualTo(400);
        assertThat(error).isNotNull();
        assertThat(error.mensaje()).isEqualTo("mensaje original");
    }

    @Test
    void responde409SiSeCambiaLaEstrategiaDuranteUnRecalculo() {
        var respuesta = controlador.manejarEstrategiaEnRecalculo(new ExcepcionEstrategiaEnRecalculo());

        assertThat(respuesta.getStatusCode().value()).isEqualTo(409);
        assertThat(cuerpo(respuesta).mensaje())
                .isEqualTo("No se puede cambiar la estrategia mientras hay un recalculo en curso");
    }

    @Test
    void responde401AnteFallasDeAutenticacionSinRevelarElMotivo() {
        var respuesta = controlador.manejarAutenticacion(new BadCredentialsException("clave incorrecta"));

        assertThat(respuesta.getStatusCode().value()).isEqualTo(401);
        assertThat(cuerpo(respuesta).mensaje()).isEqualTo("La autenticacion es requerida");
    }

    @Test
    void describeLasRestriccionesVioladasConElUltimoTramoDeLaRuta() {
        Set<ConstraintViolation<?>> violaciones = new HashSet<>();
        violaciones.add(violacion("recargar.request.monto", "debe ser positivo"));
        violaciones.add(violacion("dias", "debe ser 7, 30 o 90"));

        var respuesta = controlador.manejarRestricciones(new ConstraintViolationException("invalido", violaciones));

        assertThat(respuesta.getStatusCode().value()).isEqualTo(400);
        assertThat(cuerpo(respuesta).mensaje()).isEqualTo("La solicitud no supera las validaciones");
        // ConstraintViolationException copia las violaciones a un HashSet: el orden no esta garantizado.
        assertThat(cuerpo(respuesta).detalle().split("; "))
                .containsExactlyInAnyOrder("monto: debe ser positivo", "dias: debe ser 7, 30 o 90");
    }

    @Test
    void usaElMensajeDeLaExcepcionSiNoHayRestriccionesVioladas() {
        var respuesta = controlador.manejarRestricciones(new ConstraintViolationException("sin detalle", Set.of()));

        assertThat(cuerpo(respuesta).detalle()).isEqualTo("sin detalle");
    }

    @Test
    void losErroresInternosDeSpringConEstado5xxOcultanElDetalle() {
        var respuesta = controlador.handleExceptionInternal(new IllegalStateException("pool agotado"), null,
                new HttpHeaders(), HttpStatus.SERVICE_UNAVAILABLE, null);

        assertThat(respuesta.getStatusCode().value()).isEqualTo(503);
        assertThat(cuerpo(respuesta).mensaje()).isEqualTo("Ocurrio un error inesperado");
        assertThat(cuerpo(respuesta).detalle()).isEqualTo("Service Unavailable");
    }

    @Test
    void losErroresDeSpringCon4xxUsanElDetalleDelProblema() {
        var excepcion = new HttpRequestMethodNotSupportedException("PATCH", List.of("GET"));

        var respuesta = controlador.handleExceptionInternal(excepcion, null, new HttpHeaders(),
                HttpStatus.METHOD_NOT_ALLOWED, null);

        assertThat(respuesta.getStatusCode().value()).isEqualTo(405);
        assertThat(cuerpo(respuesta).mensaje()).isEqualTo(excepcion.getBody().getDetail());
    }

    @Test
    void sinMensajeNiEstadoConocidoUsaElCodigoComoFrase() {
        var respuesta = controlador.handleExceptionInternal(new IllegalStateException(" "), null,
                new HttpHeaders(), HttpStatusCode.valueOf(499), null);

        assertThat(respuesta.getStatusCode().value()).isEqualTo(499);
        assertThat(cuerpo(respuesta).mensaje()).isEqualTo("499");
        assertThat(cuerpo(respuesta).detalle()).isEqualTo("499");
    }

    private static RespuestaError cuerpo(org.springframework.http.ResponseEntity<Object> respuesta) {
        assertThat(respuesta.getBody()).isInstanceOf(RespuestaError.class);
        return (RespuestaError) respuesta.getBody();
    }

    private static ConstraintViolation<?> violacion(String ruta, String mensaje) {
        Path path = mock(Path.class);
        when(path.toString()).thenReturn(ruta);
        ConstraintViolation<?> violacion = mock(ConstraintViolation.class);
        when(violacion.getPropertyPath()).thenReturn(path);
        when(violacion.getMessage()).thenReturn(mensaje);
        return violacion;
    }
}
