package unq.losrecursionistas.backend.configuration;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * Habilita la cache de Spring. El {@code CacheManager} de Caffeine lo autoconfigura Spring Boot
 * con {@code spring.cache.*} de {@code application.yml}, que tambien publica sus metricas.
 *
 * <p>La invalidacion debe ocurrir despues del commit: si no, una lectura concurrente podria
 * volver a cachear el ranking viejo. Se fija el orden del advice de cache inmediatamente por
 * delante del transaccional ({@code LOWEST_PRECEDENCE}), asi lo envuelve: el
 * {@code @CacheEvict} corre cuando la transaccion del metodo ya hizo commit, y un acierto de
 * {@code @Cacheable} responde sin abrir transaccion ni tomar una conexion del pool. Se descarto
 * {@code TransactionAwareCacheManagerProxy} porque obliga a reemplazar el {@code CacheManager}
 * autoconfigurado y aun asi abre una transaccion en cada acierto. Supuesto: los metodos
 * anotados son el borde de la transaccion (hoy los invocan schedulers, workers y controllers
 * no transaccionales); si se los llamara dentro de otra transaccion, la invalidacion
 * ocurriria antes del commit externo.
 */
@Configuration
@EnableCaching(order = Ordered.LOWEST_PRECEDENCE - 1)
public class ConfiguracionCache {
}
