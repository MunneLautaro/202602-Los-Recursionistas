import { useEffect, useState } from "react"
import { fetchJugadores } from "../api/jugadoresApi"
import type { JugadorResponseDTO } from "../types"
import { jugadorComparadorSelectorStyles as styles } from "./JugadorComparadorSelector.styles"

interface JugadorComparadorSelectorProps {
  identificador: string
  etiqueta: string
  seleccionado: JugadorResponseDTO | null
  idsExcluidos: number[]
  onSeleccionar: (jugador: JugadorResponseDTO | null) => void
}

export function JugadorComparadorSelector({
  identificador,
  etiqueta,
  seleccionado,
  idsExcluidos,
  onSeleccionar,
}: JugadorComparadorSelectorProps) {
  const [busqueda, setBusqueda] = useState(seleccionado?.nombre ?? "")
  const [resultados, setResultados] = useState<JugadorResponseDTO[]>([])
  const [cargando, setCargando] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    const termino = busqueda.trim()
    if (seleccionado || termino.length < 2) {
      return
    }

    let vigente = true
    const temporizador = window.setTimeout(() => {
      setCargando(true)
      setError(null)
      void fetchJugadores({ nombre: termino }, 0, 8)
        .then((respuesta) => {
          if (vigente) setResultados(respuesta.content)
        })
        .catch((razon: unknown) => {
          if (vigente) {
            setResultados([])
            setError(
              razon instanceof Error
                ? razon.message
                : "No se pudieron buscar jugadores.",
            )
          }
        })
        .finally(() => {
          if (vigente) setCargando(false)
        })
    }, 250)

    return () => {
      vigente = false
      window.clearTimeout(temporizador)
    }
  }, [busqueda, seleccionado])

  const opciones = resultados.filter(
    (jugador) => !idsExcluidos.includes(jugador.id),
  )

  return (
    <div className={styles.root}>
      <label className={styles.label} htmlFor={identificador}>
        {etiqueta}
      </label>
      <input
        id={identificador}
        className={styles.input}
        value={busqueda}
        autoComplete="off"
        aria-autocomplete="list"
        placeholder="Buscar por nombre"
        aria-label={etiqueta}
        aria-expanded={opciones.length > 0 && !seleccionado}
        aria-controls={`${identificador}-resultados`}
        onChange={(evento) => {
          setBusqueda(evento.target.value)
          setResultados([])
          setCargando(false)
          setError(null)
          onSeleccionar(null)
        }}
      />
      {cargando && <small className={styles.feedback}>Buscando...</small>}
      {error && <small className={styles.error} role="alert">{error}</small>}
      {!cargando && !error && busqueda.trim().length >= 2 && !seleccionado && opciones.length === 0 && (
        <small className={styles.feedback}>No se encontraron jugadores disponibles.</small>
      )}
      {!seleccionado && opciones.length > 0 && (
        <div id={`${identificador}-resultados`} className={styles.results} role="listbox">
          {opciones.map((jugador) => (
            <button
              key={jugador.id}
              type="button"
              role="option"
              aria-selected={false}
              className={styles.result}
              onClick={() => {
                setBusqueda(jugador.nombre)
                setResultados([])
                setError(null)
                onSeleccionar(jugador)
              }}
            >
              {jugador.nombre}
              {jugador.equipo ? ` · ${jugador.equipo.nombre}` : ""}
            </button>
          ))}
        </div>
      )}
    </div>
  )
}
