package unq.losrecursionistas.backend.controller;

import org.junit.jupiter.api.Test;
import unq.losrecursionistas.backend.exceptions.ExcepcionValidacion;
import unq.losrecursionistas.backend.model.ActividadDiariaCotizacion;
import unq.losrecursionistas.backend.model.ActividadDiariaMercado;
import unq.losrecursionistas.backend.service.interfaces.MetricasNegocio;
import unq.losrecursionistas.backend.service.interfaces.ObservabilidadService;
import unq.losrecursionistas.backend.service.interfaces.ObservabilidadService.ResumenNegocio;
import unq.losrecursionistas.backend.service.interfaces.ObservabilidadService.ResumenRendimiento;
import unq.losrecursionistas.backend.service.interfaces.ObservabilidadService.ResumenTecnico;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ObservabilidadAdminControllerTest {

    private static final OffsetDateTime INSTANTE = OffsetDateTime.of(2026, 12, 1, 10, 0, 0, 0, ZoneOffset.ofHours(-3));
    private static final LocalDate HASTA = LocalDate.of(2026, 12, 1);
    private static final LocalDate DESDE = HASTA.minusDays(6);

    private final ObservabilidadService servicio = mock(ObservabilidadService.class);
    private final ObservabilidadAdminController controller = new ObservabilidadAdminController(servicio);

    @Test
    void negocioRechazaPeriodosDistintosDe7_30_O_90SinConsultarElServicio() {
        assertThatThrownBy(() -> controller.negocio(15))
                .isInstanceOf(ExcepcionValidacion.class)
                .hasMessage("El periodo debe ser 7, 30 o 90 dias");
        verifyNoInteractions(servicio);
    }

    @Test
    void negocioMapeaMetricasEnVivoTotalesYSeriesDiarias() {
        when(servicio.resumenNegocio(7)).thenReturn(resumenNegocio());

        var respuesta = controller.negocio(7);

        assertThat(respuesta.dias()).isEqualTo(7);
        assertThat(respuesta.desde()).isEqualTo(DESDE);
        assertThat(respuesta.hasta()).isEqualTo(HASTA);
        assertThat(respuesta.enVivo().rechazosSaldoInsuficiente()).isEqualTo(2);
        assertThat(respuesta.enVivo().recalculosExitosos()).isEqualTo(5);
        assertThat(respuesta.enVivo().duracionUltimoRecalculoMs()).isEqualTo(120L);
        assertThat(respuesta.enVivo().variacionPromedioUltimoRecalculo()).isEqualByComparingTo("0.05");
        assertThat(respuesta.actual().tokensEnCirculacion()).isEqualTo(300);
        assertThat(respuesta.actual().estrategiaActiva().codigo()).isEqualTo("PERFORMANCE_GENERAL");
        assertThat(respuesta.periodo().emparejamientos()).isEqualTo(4);
        assertThat(respuesta.periodo().volumenCreditos()).isEqualByComparingTo("1500.50");
        assertThat(respuesta.serieMercado()).singleElement().satisfies(dia -> {
            assertThat(dia.dia()).isEqualTo(HASTA);
            assertThat(dia.ordenesCompra()).isEqualTo(3);
            assertThat(dia.emparejamientos()).isEqualTo(2);
        });
        assertThat(respuesta.serieCotizacion()).singleElement().satisfies(dia -> {
            assertThat(dia.jugadoresCotizados()).isEqualTo(10);
            assertThat(dia.variacionPromedio()).isEqualByComparingTo("0.02");
        });
    }

    @Test
    void tecnicoMapeaSaludRequestsJvmYPool() {
        when(servicio.resumenTecnico()).thenReturn(resumenTecnico());

        var respuesta = controller.tecnico();

        assertThat(respuesta.instante()).isEqualTo(INSTANTE);
        assertThat(respuesta.salud().estado()).isEqualTo("UP");
        assertThat(respuesta.salud().componentes()).singleElement()
                .isEqualTo(new unq.losrecursionistas.backend.controller.dto.observabilidad
                        .ResumenTecnicoResponse.Componente("db", "UP"));
        assertThat(respuesta.requests().total()).isEqualTo(40);
        assertThat(respuesta.requests().endpoints()).singleElement().satisfies(endpoint -> {
            assertThat(endpoint.uri()).isEqualTo("/api/jugadores");
            assertThat(endpoint.erroresServidor()).isEqualTo(1);
        });
        assertThat(respuesta.jvm().threadsVivos()).isEqualTo(25.0);
        assertThat(respuesta.poolConexiones().maximas()).isEqualTo(10.0);
    }

    @Test
    void rendimientoMapeaPercentilesSlaYCacheDelRanking() {
        when(servicio.resumenRendimiento()).thenReturn(resumenRendimiento());

        var respuesta = controller.rendimiento();

        assertThat(respuesta.global().p95Ms()).isEqualTo(250.0);
        assertThat(respuesta.endpoints()).singleElement().satisfies(endpoint -> {
            assertThat(endpoint.metodo()).isEqualTo("GET");
            assertThat(endpoint.p99Ms()).isEqualTo(480.0);
        });
        assertThat(respuesta.slaRanking().objetivoP95Ms()).isEqualTo(500);
        assertThat(respuesta.slaRanking().cumple()).isTrue();
        assertThat(respuesta.cacheRanking().aciertos()).isEqualTo(8);
        assertThat(respuesta.cacheRanking().tasaAciertos()).isEqualTo(0.8);
    }

    private static ResumenNegocio resumenNegocio() {
        var enVivo = new MetricasNegocio.MetricasEnVivo(INSTANTE, 2, 5, 1, 120L, 100L, 10,
                new BigDecimal("0.05"));
        var actual = new ObservabilidadService.Actual(300,
                new ObservabilidadService.EstrategiaActiva("PERFORMANCE_GENERAL", "Rendimiento general"));
        var totales = new ObservabilidadService.TotalesPeriodo(6, 5, 4, new BigDecimal("1500.50"), 10,
                new BigDecimal("0.02"));
        return new ResumenNegocio(7, DESDE, HASTA, enVivo, actual, totales,
                List.of(new ActividadDiariaMercado(HASTA, 3, 1, 2, new BigDecimal("700.00"))),
                List.of(new ActividadDiariaCotizacion(HASTA, 10, new BigDecimal("0.02"), 8)));
    }

    private static ResumenTecnico resumenTecnico() {
        return new ResumenTecnico(INSTANTE,
                new ObservabilidadService.Salud("UP", List.of(new ObservabilidadService.ComponenteSalud("db", "UP"))),
                new ObservabilidadService.ResumenRequests(40, 12.5, 0.05, 0.025,
                        List.of(new ObservabilidadService.EndpointRequests("GET", "/api/jugadores", 40, 2, 1, 12.5))),
                new ObservabilidadService.Jvm(1024.0, 4096.0, 25.0, 0.1, 0.2, 3600.0),
                new ObservabilidadService.PoolConexiones(1.0, 9.0, 0.0, 10.0));
    }

    private static ResumenRendimiento resumenRendimiento() {
        return new ResumenRendimiento(INSTANTE,
                new ObservabilidadService.RendimientoGlobal(100, 50.0, 250.0, 480.0, 0.02, 0.01),
                List.of(new ObservabilidadService.EndpointRendimiento("GET", "/api/cotizaciones/ranking", 60,
                        0.0, 0.0, 40.0, 200.0, 480.0)),
                new ObservabilidadService.SlaRanking(500, 200.0, 0.97, 0.99, 60, true),
                new ObservabilidadService.CacheRanking(8, 2, 0.8, 3.0));
    }
}
