package unq.losrecursionistas.backend.auditoria;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.validation.BindingResult;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.NullNode;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.node.StringNode;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.security.Principal;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Arma el JSON de parámetros de una invocación auditada: omite los objetos de
 * infraestructura e identidad, enmascara los datos sensibles a cualquier profundidad y
 * trunca el resultado al largo máximo configurado.
 */
final class SerializadorParametrosAuditoria {

    static final String MASCARA = "***";
    static final String NO_SERIALIZABLE = "<no serializable>";
    static final String MARCA_TRUNCADO = "...";

    private static final Set<String> NOMBRES_SENSIBLES = Set.of("contrasena", "password", "token", "secret");
    private static final List<Class<?>> TIPOS_OMITIDOS = List.of(
            HttpServletRequest.class, HttpServletResponse.class, MultipartFile.class,
            Authentication.class, Principal.class, UserDetails.class, BindingResult.class);

    private final ObjectMapper objectMapper;
    private final int largoMaximo;

    SerializadorParametrosAuditoria(ObjectMapper objectMapper, int largoMaximo) {
        this.objectMapper = objectMapper;
        this.largoMaximo = largoMaximo;
    }

    /**
     * Devuelve los parámetros como un objeto JSON nombre -> valor, ya enmascarado y truncado.
     */
    String serializar(MethodSignature firma, Object[] argumentos) {
        Method metodo = firma.getMethod();
        String[] nombres = firma.getParameterNames();
        Class<?>[] tipos = metodo.getParameterTypes();
        Annotation[][] anotaciones = metodo.getParameterAnnotations();
        ObjectNode parametros = objectMapper.createObjectNode();
        for (int i = 0; i < argumentos.length; i++) {
            if (!debeOmitirse(tipos[i], anotaciones[i], argumentos[i])) {
                String nombre = nombres == null ? "arg" + i : nombres[i];
                parametros.set(nombre, valorAuditable(nombre, argumentos[i]));
            }
        }
        return truncar(objectMapper.writeValueAsString(parametros));
    }

    private static boolean debeOmitirse(Class<?> tipo, Annotation[] anotaciones, Object valor) {
        return TIPOS_OMITIDOS.stream()
                .anyMatch(omitido -> omitido.isAssignableFrom(tipo) || omitido.isInstance(valor))
                || Arrays.stream(anotaciones)
                .anyMatch(anotacion -> anotacion.annotationType() == AuthenticationPrincipal.class);
    }

    private JsonNode valorAuditable(String nombre, Object valor) {
        if (esNombreSensible(nombre)) {
            return StringNode.valueOf(MASCARA);
        }
        try {
            JsonNode nodo = objectMapper.valueToTree(valor);
            if (nodo == null) {
                return NullNode.getInstance();
            }
            enmascarar(nodo);
            return nodo;
        } catch (JacksonException | IllegalArgumentException noSerializable) {
            return StringNode.valueOf(NO_SERIALIZABLE);
        }
    }

    private static void enmascarar(JsonNode nodo) {
        if (nodo instanceof ObjectNode objeto) {
            for (String propiedad : List.copyOf(objeto.propertyNames())) {
                if (esNombreSensible(propiedad)) {
                    objeto.put(propiedad, MASCARA);
                } else {
                    enmascarar(objeto.get(propiedad));
                }
            }
        } else if (nodo.isArray()) {
            nodo.values().forEach(SerializadorParametrosAuditoria::enmascarar);
        }
    }

    private static boolean esNombreSensible(String nombre) {
        return NOMBRES_SENSIBLES.contains(nombre.toLowerCase(Locale.ROOT));
    }

    private String truncar(String json) {
        return json.length() <= largoMaximo ? json : json.substring(0, largoMaximo) + MARCA_TRUNCADO;
    }
}
