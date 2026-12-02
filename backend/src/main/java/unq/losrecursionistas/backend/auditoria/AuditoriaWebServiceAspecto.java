package unq.losrecursionistas.backend.auditoria;

import jakarta.servlet.http.HttpServletRequest;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.spi.LoggingEventBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.Method;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.TimeUnit;

/**
 * Auditoría técnica de los web services publicados con {@code @RestController}.
 *
 * <p>Registra una línea por invocación en el logger {@code AUDITORIA} con el timestamp,
 * el usuario, la operación, los datos HTTP, los parámetros enmascarados, el tiempo de
 * ejecución y el resultado. El Correlation ID llega por el MDC. No registra el valor de
 * retorno y nunca altera la respuesta ni la excepción del endpoint.
 *
 * <p>No reemplaza la auditoría financiera inmutable del Principio XVI.
 */
@Aspect
@Component
public class AuditoriaWebServiceAspecto {

    static final String NOMBRE_LOGGER = "AUDITORIA";
    static final String USUARIO_ANONIMO = "anonimo";
    static final String RESULTADO_EXITO = "EXITO";
    static final String RESULTADO_ERROR = "ERROR";

    private static final String MENSAJE = "Invocacion de web service";
    private static final Logger AUDITORIA = LoggerFactory.getLogger(NOMBRE_LOGGER);

    private final SerializadorParametrosAuditoria serializador;
    private final ZoneId zonaHoraria;

    public AuditoriaWebServiceAspecto(ObjectMapper objectMapper,
                                      @Value("${spring.time-zone:America/Argentina/Buenos_Aires}") String zonaHoraria,
                                      @Value("${auditoria.parametros.largo-maximo:2000}") int largoMaximoParametros) {
        this.serializador = new SerializadorParametrosAuditoria(objectMapper, largoMaximoParametros);
        this.zonaHoraria = ZoneId.of(zonaHoraria);
    }

    /**
     * Ejecuta el endpoint y registra la invocación en un {@code finally}. Si el endpoint
     * lanza una excepción, se relanza la misma instancia sin envolverla.
     */
    @Around("@within(org.springframework.web.bind.annotation.RestController)")
    public Object auditar(ProceedingJoinPoint puntoDeUnion) throws Throwable {
        long inicio = System.nanoTime();
        boolean exito = false;
        Exception falla = null;
        try {
            Object resultado = puntoDeUnion.proceed();
            exito = true;
            return resultado;
        } catch (Exception excepcion) {
            falla = excepcion;
            throw excepcion;
        } finally {
            long tiempoEjecucionMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - inicio);
            registrar(puntoDeUnion, tiempoEjecucionMs, exito, falla);
        }
    }

    private void registrar(ProceedingJoinPoint puntoDeUnion, long tiempoEjecucionMs,
                           boolean exito, Exception falla) {
        if (!AUDITORIA.isInfoEnabled()) {
            return;
        }
        try {
            MethodSignature firma = (MethodSignature) puntoDeUnion.getSignature();
            Method metodo = firma.getMethod();
            LoggingEventBuilder evento = AUDITORIA.atInfo()
                    .addKeyValue("timestamp", ZonedDateTime.now(zonaHoraria)
                            .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))
                    .addKeyValue("usuario", usuarioActual())
                    .addKeyValue("operacion",
                            metodo.getDeclaringClass().getSimpleName() + "." + metodo.getName());
            agregarDatosHttp(evento);
            evento.addKeyValue("parametros", serializador.serializar(firma, puntoDeUnion.getArgs()))
                    .addKeyValue("tiempoEjecucionMs", tiempoEjecucionMs)
                    .addKeyValue("resultado", exito ? RESULTADO_EXITO : RESULTADO_ERROR);
            if (falla != null) {
                evento.addKeyValue("excepcion", falla.getClass().getSimpleName());
            }
            evento.log(MENSAJE);
        } catch (RuntimeException errorAuditoria) {
            // El logger AUDITORIA escribe solo en el archivo de auditoria; la falla se informa
            // en el log general, con el logger de la clase obtenido solo en este caso excepcional.
            LoggerFactory.getLogger(AuditoriaWebServiceAspecto.class).warn(
                    "No se pudo registrar la auditoria del web service {}",
                    puntoDeUnion.getSignature(), errorAuditoria);
        }
    }

    private static String usuarioActual() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion == null
                || autenticacion instanceof AnonymousAuthenticationToken
                || !autenticacion.isAuthenticated()) {
            return USUARIO_ANONIMO;
        }
        return autenticacion.getName();
    }

    private static void agregarDatosHttp(LoggingEventBuilder evento) {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes atributos) {
            HttpServletRequest request = atributos.getRequest();
            evento.addKeyValue("httpMetodo", request.getMethod())
                    .addKeyValue("uri", request.getRequestURI());
        }
    }
}
