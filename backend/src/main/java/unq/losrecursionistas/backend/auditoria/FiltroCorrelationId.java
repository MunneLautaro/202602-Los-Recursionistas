package unq.losrecursionistas.backend.auditoria;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Asigna un Correlation ID a cada request. Reutiliza el header {@code X-Correlation-Id}
 * entrante solo si tiene formato válido (evita inyección en los logs); si no, genera un
 * UUID. Lo publica en el MDC y en el header de la respuesta.
 *
 * <p>Tiene máxima precedencia para correr antes de la cadena de Spring Security, así las
 * respuestas 401/403 también llevan el header.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class FiltroCorrelationId extends OncePerRequestFilter {

    static final String HEADER = "X-Correlation-Id";
    static final String CLAVE_MDC = "correlationId";

    private static final Pattern FORMATO_VALIDO = Pattern.compile("^[A-Za-z0-9-]{1,64}$");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String correlationId = resolver(request.getHeader(HEADER));
        MDC.put(CLAVE_MDC, correlationId);
        response.setHeader(HEADER, correlationId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(CLAVE_MDC);
        }
    }

    private static String resolver(String recibido) {
        if (recibido != null && FORMATO_VALIDO.matcher(recibido).matches()) {
            return recibido;
        }
        return UUID.randomUUID().toString();
    }
}
