import { useMemo, useRef, useState } from "react"
import {
  CartesianGrid,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts"
import { fetchComparacionCotizaciones } from "../api/jugadoresApi"
import type {
  JugadorResponseDTO,
  QuoteComparisonSeries,
} from "../types"
import { JugadorComparadorSelector } from "./JugadorComparadorSelector"
import { comparadorCotizacionesStyles as styles } from "./ComparadorCotizaciones.styles"

type Periodo = 7 | 30 | 90

interface DatoGrafico {
  fecha: string
  [clave: string]: string | number | null
}

const COLORES_SERIES = ["#DFFF00", "#6952D1", "#FF5528"]
const FORMATO_VALOR = new Intl.NumberFormat("es-AR", {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
})
const FORMATO_PORCENTAJE = new Intl.NumberFormat("es-AR", {
  style: "percent",
  minimumFractionDigits: 1,
  maximumFractionDigits: 1,
  signDisplay: "exceptZero",
})
const FORMATO_FECHA = new Intl.DateTimeFormat("es-AR", {
  day: "2-digit",
  month: "short",
  timeZone: "UTC",
})

function fechaLocal(fecha: Date): string {
  const anio = fecha.getFullYear()
  const mes = String(fecha.getMonth() + 1).padStart(2, "0")
  const dia = String(fecha.getDate()).padStart(2, "0")
  return `${anio}-${mes}-${dia}`
}

function obtenerRango(periodo: Periodo): { desde: string; hasta: string } {
  const hasta = new Date()
  const desde = new Date(hasta)
  desde.setDate(desde.getDate() - periodo + 1)
  return { desde: fechaLocal(desde), hasta: fechaLocal(hasta) }
}

function crearDatosGrafico(series: QuoteComparisonSeries[]): DatoGrafico[] {
  const datosPorFecha = new Map<string, DatoGrafico>()

  series.forEach((serie) => {
    serie.puntos.forEach((punto) => {
      const fecha = punto.fecha.slice(0, 10)
      const dato = datosPorFecha.get(fecha) ?? { fecha }
      dato[`jugador-${serie.jugadorId}`] = punto.valor
      datosPorFecha.set(fecha, dato)
    })
  })

  return [...datosPorFecha.values()].sort((primero, segundo) =>
    primero.fecha.localeCompare(segundo.fecha),
  )
}

function textoVariacion(serie: QuoteComparisonSeries): string {
  if (serie.puntos.length < 2) return "Variación: N/D"

  const primero = serie.puntos[0].valor
  const ultimo = serie.puntos[serie.puntos.length - 1].valor
  const diferencia = ultimo - primero
  const porcentaje = primero !== 0 ? diferencia / primero : null
  const textoValor = `${diferencia > 0 ? "+" : ""}${FORMATO_VALOR.format(diferencia)}`
  const textoPorcentaje =
    porcentaje === null ? "" : ` (${FORMATO_PORCENTAJE.format(porcentaje)})`
  return `Variación: ${textoValor}${textoPorcentaje}`
}

export function ComparadorCotizaciones() {
  const [selecciones, setSelecciones] = useState<
    Array<JugadorResponseDTO | null>
  >([null, null, null])
  const [tercerJugadorVisible, setTercerJugadorVisible] = useState(false)
  const [periodo, setPeriodo] = useState<Periodo>(30)
  const [series, setSeries] = useState<QuoteComparisonSeries[] | null>(null)
  const [cargando, setCargando] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const solicitudActual = useRef(0)

  const jugadoresSeleccionados = useMemo(
    () => selecciones.filter((jugador): jugador is JugadorResponseDTO => jugador !== null),
    [selecciones],
  )
  const datosGrafico = useMemo(
    () => crearDatosGrafico(series ?? []),
    [series],
  )

  const actualizarSeleccion = (
    indice: number,
    jugador: JugadorResponseDTO | null,
  ) => {
    solicitudActual.current += 1
    setCargando(false)
    setSelecciones((actuales) =>
      actuales.map((actual, posicion) => (posicion === indice ? jugador : actual)),
    )
    setSeries(null)
    setError(null)
  }

  const comparar = async () => {
    if (jugadoresSeleccionados.length < 2) return

    const solicitud = ++solicitudActual.current
    setCargando(true)
    setError(null)
    setSeries(null)
    try {
      const rango = obtenerRango(periodo)
      const respuesta = await fetchComparacionCotizaciones(
        jugadoresSeleccionados.map((jugador) => jugador.id),
        rango,
      )
      if (solicitud === solicitudActual.current) setSeries(respuesta)
    } catch (razon) {
      if (solicitud === solicitudActual.current) {
        setError(
          razon instanceof Error
            ? razon.message
            : "No se pudieron comparar las cotizaciones.",
        )
      }
    } finally {
      if (solicitud === solicitudActual.current) setCargando(false)
    }
  }

  const cantidadSelectores = tercerJugadorVisible ? 3 : 2
  const datosDisponibles = datosGrafico.length > 0

  return (
    <section className={styles.root}>
      <header className={styles.header}>
        <span className={styles.eyebrow}>
          <span className="ui-dot" aria-hidden="true" />
          Mercado de jugadores
        </span>
        <h1 className="ui-page-title">Comparador de cotizaciones</h1>
        <p className="max-w-3xl text-sm text-[var(--text)] sm:text-base">
          Elegí dos o tres jugadores para comparar cómo evolucionó el valor de
          sus tokens en el período seleccionado.
        </p>
      </header>

      <div className={styles.controls}>
        <div className="grid gap-4 md:grid-cols-2">
          {Array.from({ length: cantidadSelectores }, (_, indice) => {
            const jugadorActual = selecciones[indice]
            const idsExcluidos = selecciones.reduce<number[]>(
              (ids, jugador, posicion) => {
                if (jugador !== null && posicion !== indice) ids.push(jugador.id)
                return ids
              },
              [],
            )
            return (
              <JugadorComparadorSelector
                key={indice}
                identificador={`jugador-comparador-${indice + 1}`}
                etiqueta={`Jugador ${indice + 1}`}
                seleccionado={jugadorActual}
                idsExcluidos={idsExcluidos}
                onSeleccionar={(jugador) => actualizarSeleccion(indice, jugador)}
              />
            )
          })}
        </div>

        <div className={styles.actions}>
          <div className={styles.periods}>
            <span className={styles.periodLabel}>Período</span>
            <div className={styles.periodGroup} aria-label="Período de comparación">
              {([7, 30, 90] as const).map((dias) => (
                <button
                  key={dias}
                  type="button"
                  className={`${styles.periodButton} ${periodo === dias ? styles.periodSelected : ""}`}
                  aria-pressed={periodo === dias}
                  disabled={cargando}
                  onClick={() => {
                    setPeriodo(dias)
                    setSeries(null)
                    setError(null)
                  }}
                >
                  {dias} días
                </button>
              ))}
            </div>
          </div>

          {!tercerJugadorVisible ? (
            <button
              type="button"
              className={styles.addButton}
              disabled={cargando}
              onClick={() => setTercerJugadorVisible(true)}
            >
              + Agregar jugador
            </button>
          ) : (
            <button
              type="button"
              className={styles.removeButton}
              disabled={cargando}
              onClick={() => {
                setTercerJugadorVisible(false)
                actualizarSeleccion(2, null)
              }}
            >
              Quitar tercer jugador
            </button>
          )}

          <button
            type="button"
            className={styles.compareButton}
            disabled={cargando || jugadoresSeleccionados.length < 2}
            onClick={() => void comparar()}
          >
            {cargando ? "Comparando..." : "Comparar"}
          </button>
        </div>
      </div>

      {error && <p className={styles.alert} role="alert">{error}</p>}

      {series && (
        <section className={styles.results} aria-label="Resultado de la comparación">
          <div className={styles.summaries}>
            {jugadoresSeleccionados.map((jugador, indice) => {
              const serie = series.find((item) => item.jugadorId === jugador.id)
              const ultimaCotizacion = serie?.puntos.at(-1)
              return (
                <article
                  key={jugador.id}
                  className={styles.summary}
                  style={{ borderLeftColor: COLORES_SERIES[indice] }}
                >
                  <h2 className={styles.summaryName}>{jugador.nombre}</h2>
                  {ultimaCotizacion ? (
                    <>
                      <p className={styles.summaryValue}>
                        {FORMATO_VALOR.format(ultimaCotizacion.valor)}
                      </p>
                      <p className={styles.summaryChange}>
                        {serie ? textoVariacion(serie) : "Sin cotizaciones"}
                      </p>
                    </>
                  ) : (
                    <p className={styles.summaryChange}>
                      Sin cotizaciones en el período
                    </p>
                  )}
                </article>
              )
            })}
          </div>

          {!datosDisponibles ? (
            <p className={styles.empty}>
              No hay cotizaciones en el período seleccionado.
            </p>
          ) : (
            <div className={styles.chart}>
              <div className={styles.legend}>
                {jugadoresSeleccionados.map((jugador, indice) => (
                  <span key={jugador.id} className={styles.legendItem}>
                    <span
                      className={styles.legendDot}
                      style={{ backgroundColor: COLORES_SERIES[indice] }}
                      aria-hidden="true"
                    />
                    {jugador.nombre}
                  </span>
                ))}
              </div>
              <figure
                className={styles.chartArea}
                aria-label={`Comparación de cotizaciones durante ${periodo} días`}
              >
                <ResponsiveContainer width="100%" height="100%">
                  <LineChart data={datosGrafico} margin={{ top: 12, right: 16, bottom: 4, left: 8 }}>
                    <CartesianGrid
                      vertical={false}
                      stroke="rgba(255,255,255,0.08)"
                    />
                    <XAxis
                      dataKey="fecha"
                      tickFormatter={(fecha: string) =>
                        FORMATO_FECHA.format(new Date(`${fecha}T00:00:00Z`))
                      }
                      tick={{ fill: "var(--text)", fontSize: 11 }}
                      tickLine={false}
                      axisLine={{ stroke: "var(--border)" }}
                    />
                    <YAxis
                      tickFormatter={(valor: number) => FORMATO_VALOR.format(valor)}
                      tick={{ fill: "var(--text)", fontSize: 11 }}
                      tickLine={false}
                      axisLine={false}
                      width={72}
                    />
                    <Tooltip
                      contentStyle={{
                        backgroundColor: "#0c0e15",
                        border: "1px solid var(--border)",
                        borderRadius: "12px",
                        color: "var(--text-h)",
                      }}
                    />
                    {jugadoresSeleccionados.map((jugador, indice) => (
                      <Line
                        key={jugador.id}
                        type="monotone"
                        dataKey={`jugador-${jugador.id}`}
                        name={jugador.nombre}
                        stroke={COLORES_SERIES[indice]}
                        strokeWidth={2}
                        dot={false}
                        connectNulls={false}
                        isAnimationActive={false}
                      />
                    ))}
                  </LineChart>
                </ResponsiveContainer>
              </figure>
            </div>
          )}
        </section>
      )}
    </section>
  )
}
