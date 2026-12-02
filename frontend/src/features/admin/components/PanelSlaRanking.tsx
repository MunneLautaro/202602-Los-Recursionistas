import type { SlaRanking } from "../types";
import { panelSlaRankingStyles as styles } from "./PanelSlaRanking.styles";
import { TarjetaMetrica } from "./TarjetaMetrica";
import { formatearMilisegundos, formatearNumero, formatearPorcentaje } from "./temaGraficos";

export interface PanelSlaRankingProps {
  sla: SlaRanking;
}

function badgeDe(cumple: boolean | null): { texto: string; clase: string } {
  if (cumple === null) {
    return { texto: "Sin datos", clase: styles.badgeNeutro };
  }
  return cumple
    ? { texto: "Cumple", clase: styles.badgePositivo }
    : { texto: "No cumple", clase: styles.badgeAlerta };
}

/** SLA de GET /players/ranking: p95 medido contra el objetivo y proporción de requests dentro de cada límite. */
export function PanelSlaRanking({ sla }: PanelSlaRankingProps) {
  const badge = badgeDe(sla.cumple);
  const objetivo = formatearMilisegundos(sla.objetivoP95Ms);

  return (
    <section className={styles.marco} aria-labelledby="sla-ranking-titulo">
      <div className={styles.cabecera}>
        <h3 id="sla-ranking-titulo" className={styles.titulo}>SLA del ranking (GET /players/ranking)</h3>
        <span className={badge.clase} role="status" aria-label={`Estado del SLA: ${badge.texto}`}>
          {badge.texto}
        </span>
      </div>
      <div className={styles.tarjetas}>
        <TarjetaMetrica etiqueta="Objetivo p95" valor={`< ${objetivo}`} />
        <TarjetaMetrica
          etiqueta="p95 medido"
          valor={formatearMilisegundos(sla.p95Ms)}
          tono={sla.cumple === false ? "alerta" : "neutro"}
        />
        <TarjetaMetrica etiqueta={`Dentro de ${objetivo}`} valor={formatearPorcentaje(sla.proporcionDentroObjetivo)} />
        <TarjetaMetrica etiqueta="Dentro de 1 s" valor={formatearPorcentaje(sla.proporcionDentroUnSegundo)} />
      </div>
      <p className={styles.nota}>
        {formatearNumero(sla.muestras)} muestras. Cumple si al menos el 95 % de los requests responde dentro del objetivo.
      </p>
    </section>
  );
}
