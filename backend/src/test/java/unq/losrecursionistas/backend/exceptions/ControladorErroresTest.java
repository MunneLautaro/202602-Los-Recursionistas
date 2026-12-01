package unq.losrecursionistas.backend.exceptions;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;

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
}
