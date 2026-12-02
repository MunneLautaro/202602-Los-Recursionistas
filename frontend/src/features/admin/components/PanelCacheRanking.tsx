import type { CacheRanking } from "../types";
import { panelCacheRankingStyles as styles } from "./PanelCacheRanking.styles";
import { TarjetaMetrica } from "./TarjetaMetrica";
import { formatearNumero, formatearPorcentaje } from "./temaGraficos";

export interface PanelCacheRankingProps {
  cache: CacheRanking;
}

/** Aciertos y fallos de la caché Caffeine del ranking. */
export function PanelCacheRanking({ cache }: PanelCacheRankingProps) {
  return (
    <section className={styles.marco} aria-labelledby="cache-ranking-titulo">
      <h3 id="cache-ranking-titulo" className={styles.titulo}>Caché del ranking</h3>
      <div className={styles.tarjetas}>
        <TarjetaMetrica etiqueta="Tasa de aciertos" valor={formatearPorcentaje(cache.tasaAciertos)} />
        <TarjetaMetrica etiqueta="Entradas" valor={formatearNumero(cache.entradas)} nota="actual" />
        <TarjetaMetrica etiqueta="Aciertos (hits)" valor={formatearNumero(cache.aciertos)} />
        <TarjetaMetrica etiqueta="Fallos (misses)" valor={formatearNumero(cache.fallos)} />
      </div>
      <p className={styles.nota}>Las consultas se invalidan con cada recálculo y con cada cambio de estrategia.</p>
    </section>
  );
}
