package unq.losrecursionistas.backend.service.impl;

import java.util.Collection;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * Estima percentiles a partir de histogramas de buckets, con el mismo criterio que
 * {@code histogram_quantile} de Prometheus.
 *
 * <p>Cada {@link Bucket} tiene un conteo <b>acumulado</b>: la cantidad de muestras menores o
 * iguales a su limite. Es la semantica de {@code HistogramSnapshot.histogramCounts()} en
 * Micrometer 1.x, verificada con 1.17.1. Con {@code PrometheusMeterRegistry}, el registro de
 * la aplicacion, los conteos se acumulan desde el inicio del proceso, es decir, desde el
 * ultimo reinicio. Con {@code SimpleMeterRegistry} son de una ventana deslizante (2 minutos
 * por defecto) y solo incluyen los buckets de SLO, porque ese registro ignora
 * {@code percentiles-histogram}.
 *
 * <p>Los histogramas se combinan sumando los conteos de cada limite. Por eso todos deben
 * compartir los mismos limites, como ocurre con los timers de un mismo meter. Nunca se
 * promedian percentiles. Un bucket con limite {@code +Infinity} representa las muestras que
 * superan el ultimo limite finito.
 *
 * <p>Dentro de cada bucket se interpola linealmente; el primer bucket empieza en 0. Si un
 * percentil cae en el bucket {@code +Infinity}, se devuelve el ultimo limite finito. Los
 * resultados estan en la misma unidad que los limites.
 */
public final class CalculadoraPercentiles {

    /** Limite superior del bucket y cantidad acumulada de muestras menores o iguales a el. */
    public record Bucket(double limite, double conteo) {
    }

    private final double[] limites;
    private final double[] conteos;

    private CalculadoraPercentiles(NavigableMap<Double, Double> combinados) {
        limites = combinados.keySet().stream().mapToDouble(Double::doubleValue).toArray();
        conteos = combinados.values().stream().mapToDouble(Double::doubleValue).toArray();
    }

    /** Suma los buckets de todos los histogramas por limite. */
    public static CalculadoraPercentiles combinar(Collection<? extends Collection<Bucket>> histogramas) {
        NavigableMap<Double, Double> suma = new TreeMap<>();
        histogramas.forEach(histograma ->
                histograma.forEach(bucket -> suma.merge(bucket.limite(), bucket.conteo(), Double::sum)));
        return new CalculadoraPercentiles(suma);
    }

    /** Total de muestras: el conteo acumulado del bucket de mayor limite. */
    public long muestras() {
        return Math.round(total());
    }

    /**
     * Valor estimado del cuantil indicado, entre 0 (exclusivo) y 1; null si no hay muestras.
     * Un cuantil mayor a 1 se acota a 1.
     */
    public Double percentil(double cuantil) {
        if (conteos.length == 0) {
            return null;
        }
        double total = total();
        if (total <= 0) {
            return null;
        }
        double rango = Math.min(cuantil, 1) * total;
        int ultimo = conteos.length - 1;
        int indice = 0;
        while (indice < ultimo && conteos[indice] < rango) {
            indice++;
        }
        if (Double.isInfinite(limites[indice])) {
            return limiteInferior(indice);
        }
        return interpolarValor(indice, rango);
    }

    /** Proporcion de muestras menores o iguales a {@code limite}; null si no hay muestras. */
    public Double proporcionHasta(double limite) {
        double total = total();
        return total <= 0 ? null : conteoHasta(limite) / total;
    }

    private double total() {
        return conteos.length == 0 ? 0 : conteos[conteos.length - 1];
    }

    private double conteoHasta(double limite) {
        int indice = 0;
        while (indice < limites.length && limites[indice] < limite) {
            indice++;
        }
        if (indice == limites.length) {
            return total();
        }
        if (Double.isInfinite(limites[indice])) {
            return conteoInferior(indice);
        }
        double fraccion = (limite - limiteInferior(indice)) / (limites[indice] - limiteInferior(indice));
        return conteoInferior(indice) + (conteos[indice] - conteoInferior(indice)) * fraccion;
    }

    private double interpolarValor(int indice, double rango) {
        double enBucket = conteos[indice] - conteoInferior(indice);
        double fraccion = enBucket <= 0 ? 1 : (rango - conteoInferior(indice)) / enBucket;
        return limiteInferior(indice) + (limites[indice] - limiteInferior(indice)) * fraccion;
    }

    private double limiteInferior(int indice) {
        return indice == 0 ? 0 : limites[indice - 1];
    }

    private double conteoInferior(int indice) {
        return indice == 0 ? 0 : conteos[indice - 1];
    }
}
