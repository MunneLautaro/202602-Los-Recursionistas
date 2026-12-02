import {
  Bar,
  BarChart,
  CartesianGrid,
  Legend,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import type { EndpointRendimiento, RendimientoGlobal } from "../types";
import { panelLatenciaStyles as styles } from "./PanelLatencia.styles";
import { TarjetaMetrica } from "./TarjetaMetrica";
import {
  COLOR_AMBAR,
  COLOR_CURSOR,
  COLOR_GRILLA,
  COLOR_LAVANDA,
  COLOR_MINT,
  ESTILO_EJE,
  ESTILO_TOOLTIP,
  formatearMilisegundos,
  formatearNumero,
} from "./temaGraficos";

const NOTA_PERCENTIL = "aprox. por buckets";

export interface PanelLatenciaProps {
  global: RendimientoGlobal;
  endpoints: EndpointRendimiento[];
}

interface FilaEndpoint extends EndpointRendimiento {
  etiqueta: string;
}

/** Latencia global por percentiles y comparación de p50/p95/p99 entre los endpoints con más requests. */
export function PanelLatencia({ global, endpoints }: PanelLatenciaProps) {
  const filas: FilaEndpoint[] = endpoints.map((endpoint) => ({
    ...endpoint,
    etiqueta: `${endpoint.metodo} ${endpoint.uri}`,
  }));

  return (
    <div className={styles.raiz}>
      <div className={styles.tarjetas}>
        <TarjetaMetrica etiqueta="Latencia p50" valor={formatearMilisegundos(global.p50Ms)} nota={NOTA_PERCENTIL} />
        <TarjetaMetrica etiqueta="Latencia p95" valor={formatearMilisegundos(global.p95Ms)} nota={NOTA_PERCENTIL} />
        <TarjetaMetrica etiqueta="Latencia p99" valor={formatearMilisegundos(global.p99Ms)} nota={NOTA_PERCENTIL} />
      </div>

      <figure className={styles.marco}>
        <figcaption className={styles.titulo}>Latencia por endpoint (p50, p95 y p99)</figcaption>
        {filas.length === 0 ? (
          <p className={styles.vacio}>Todavía no hay requests registrados</p>
        ) : (
          <div
            className={styles.lienzo}
            role="img"
            aria-label="Gráfico de barras horizontales agrupadas con la latencia p50, p95 y p99 en milisegundos de los endpoints con más requests"
          >
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={filas} layout="vertical" barGap={2} margin={{ top: 0, right: 16, left: 8, bottom: 0 }}>
                <CartesianGrid stroke={COLOR_GRILLA} horizontal={false} />
                <XAxis
                  type="number"
                  tickFormatter={(valor: number) => `${formatearNumero(valor)} ms`}
                  tick={ESTILO_EJE}
                  tickLine={false}
                  axisLine={false}
                />
                <YAxis type="category" dataKey="etiqueta" width={190} tick={ESTILO_EJE} tickLine={false} axisLine={false} />
                <Tooltip
                  contentStyle={ESTILO_TOOLTIP}
                  cursor={{ fill: COLOR_CURSOR }}
                  formatter={(valor, nombre) => [formatearMilisegundos(valor === null ? null : Number(valor)), nombre]}
                  labelFormatter={(etiqueta, items) => {
                    const fila = items[0]?.payload as FilaEndpoint | undefined;
                    return fila ? `${String(etiqueta)} · ${formatearNumero(fila.cantidad)} requests` : String(etiqueta);
                  }}
                />
                <Legend wrapperStyle={{ fontSize: 12 }} />
                <Bar dataKey="p50Ms" name="p50" fill={COLOR_MINT} radius={[0, 4, 4, 0]} />
                <Bar dataKey="p95Ms" name="p95" fill={COLOR_LAVANDA} radius={[0, 4, 4, 0]} />
                <Bar dataKey="p99Ms" name="p99" fill={COLOR_AMBAR} radius={[0, 4, 4, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        )}
      </figure>
    </div>
  );
}
