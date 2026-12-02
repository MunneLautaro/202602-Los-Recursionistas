package unq.losrecursionistas.backend.service;

import org.junit.jupiter.api.Test;
import unq.losrecursionistas.backend.service.impl.CalculadoraPercentiles;
import unq.losrecursionistas.backend.service.impl.CalculadoraPercentiles.Bucket;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class CalculadoraPercentilesTest {

    private static final double INFINITO = Double.POSITIVE_INFINITY;

    @Test
    void testPercentilesInterpolanLinealmenteDentroDelBucket() {
        var calculadora = CalculadoraPercentiles.combinar(List.of(
                List.of(new Bucket(10, 2), new Bucket(20, 6), new Bucket(50, 10))));

        // p50: rango 5 en (10, 20] con 4 muestras -> 10 + 10 * 3/4
        assertThat(calculadora.percentil(0.50)).isCloseTo(17.5, within(1e-9));
        // p95: rango 9.5 en (20, 50] con 4 muestras -> 20 + 30 * 3.5/4
        assertThat(calculadora.percentil(0.95)).isCloseTo(46.25, within(1e-9));
        assertThat(calculadora.percentil(0.99)).isCloseTo(49.25, within(1e-9));
        assertThat(calculadora.muestras()).isEqualTo(10);
    }

    @Test
    void testCuantilMayorAUnoSeAcotaAlMaximoSinSalirseDeLosBuckets() {
        var finitos = CalculadoraPercentiles.combinar(List.of(
                List.of(new Bucket(10, 2), new Bucket(20, 6), new Bucket(50, 10))));
        var conInfinito = CalculadoraPercentiles.combinar(List.of(
                List.of(new Bucket(10, 2), new Bucket(20, 6), new Bucket(INFINITO, 10))));

        assertThat(finitos.percentil(1.5)).isCloseTo(50, within(1e-9));
        assertThat(conInfinito.percentil(1.5)).isCloseTo(20, within(1e-9));
    }

    @Test
    void testPrimerBucketEmpiezaEnCero() {
        var calculadora = CalculadoraPercentiles.combinar(List.of(List.of(new Bucket(100, 10))));

        assertThat(calculadora.percentil(0.50)).isCloseTo(50, within(1e-9));
    }

    @Test
    void testCombinarSumaLosBucketsDeVariosHistogramasPorLimite() {
        var calculadora = CalculadoraPercentiles.combinar(List.of(
                List.of(new Bucket(10, 1), new Bucket(20, 3), new Bucket(INFINITO, 3)),
                List.of(new Bucket(10, 1), new Bucket(20, 1), new Bucket(INFINITO, 2))));

        // Combinados: <=10: 2, <=20: 4, total 5
        assertThat(calculadora.muestras()).isEqualTo(5);
        assertThat(calculadora.percentil(0.50)).isCloseTo(12.5, within(1e-9));
        assertThat(calculadora.proporcionHasta(20)).isCloseTo(0.8, within(1e-9));
    }

    @Test
    void testPercentilEnElBucketInfinitoDevuelveElUltimoLimiteFinito() {
        var calculadora = CalculadoraPercentiles.combinar(List.of(
                List.of(new Bucket(10, 2), new Bucket(20, 4), new Bucket(INFINITO, 5))));

        assertThat(calculadora.percentil(0.99)).isEqualTo(20);
    }

    @Test
    void testProporcionHastaUnLimite() {
        var calculadora = CalculadoraPercentiles.combinar(List.of(
                List.of(new Bucket(100, 4), new Bucket(200, 8), new Bucket(1000, 10))));

        assertThat(calculadora.proporcionHasta(200)).isCloseTo(0.8, within(1e-9));
        assertThat(calculadora.proporcionHasta(1000)).isCloseTo(1.0, within(1e-9));
        assertThat(calculadora.proporcionHasta(5000)).isCloseTo(1.0, within(1e-9));
        // Limite intermedio: 4 + 4 * (150 - 100) / (200 - 100) = 6 muestras
        assertThat(calculadora.proporcionHasta(150)).isCloseTo(0.6, within(1e-9));
    }

    @Test
    void testProporcionHastaUnLimiteDentroDelBucketInfinitoNoInterpola() {
        var calculadora = CalculadoraPercentiles.combinar(List.of(
                List.of(new Bucket(200, 8), new Bucket(INFINITO, 10))));

        assertThat(calculadora.proporcionHasta(500)).isCloseTo(0.8, within(1e-9));
    }

    @Test
    void testSinMuestrasDevuelveNulo() {
        var sinHistogramas = CalculadoraPercentiles.combinar(List.of());
        var conBucketsVacios = CalculadoraPercentiles.combinar(List.of(
                List.of(new Bucket(10, 0), new Bucket(INFINITO, 0))));

        assertThat(sinHistogramas.percentil(0.95)).isNull();
        assertThat(sinHistogramas.proporcionHasta(200)).isNull();
        assertThat(sinHistogramas.muestras()).isZero();
        assertThat(conBucketsVacios.percentil(0.50)).isNull();
        assertThat(conBucketsVacios.proporcionHasta(10)).isNull();
    }

    @Test
    void testTodasLasMuestrasEnUnSoloBucket() {
        var calculadora = CalculadoraPercentiles.combinar(List.of(
                List.of(new Bucket(100, 0), new Bucket(200, 10), new Bucket(500, 10), new Bucket(INFINITO, 10))));

        assertThat(calculadora.percentil(0.50)).isCloseTo(150, within(1e-9));
        assertThat(calculadora.percentil(0.95)).isCloseTo(195, within(1e-9));
        assertThat(calculadora.percentil(0.99)).isCloseTo(199, within(1e-9));
        assertThat(calculadora.proporcionHasta(100)).isZero();
        assertThat(calculadora.proporcionHasta(200)).isCloseTo(1.0, within(1e-9));
    }
}
