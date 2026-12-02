package unq.losrecursionistas.backend.service;

import org.junit.jupiter.api.Test;
import org.springframework.stereotype.Component;
import unq.losrecursionistas.backend.service.impl.estrategia.PerformanceGeneralEstrategia;
import unq.losrecursionistas.backend.service.impl.estrategia.PerformancePorPosicionEstrategia;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * El nombre del bean de cada estrategia es el codigo admitido por
 * {@code cotizacion.estrategia.activa} en camelCase: el servicio de cotizacion lo resuelve
 * ignorando guiones bajos y mayusculas. Si no coinciden, el recálculo falla en runtime.
 */
class EstrategiaCotizacionNombreBeanTest {
    @Test
    void performanceGeneralSeRegistraConElNombreConfigurable() {
        assertThat(PerformanceGeneralEstrategia.class.getAnnotation(Component.class).value())
                .isEqualTo("performanceGeneral");
    }

    @Test
    void performancePorPosicionSeRegistraConElNombreConfigurable() {
        assertThat(PerformancePorPosicionEstrategia.class.getAnnotation(Component.class).value())
                .isEqualTo("performancePorPosicion");
    }
}
