export interface EstrategiaDisponible {
  codigo: string;
  nombre: string;
  descripcion: string;
}

export interface UltimoCambioEstrategia {
  estrategiaAnterior: string | null;
  estrategiaNueva: string;
  usuarioAdmin: string;
  timestampCambio: string;
}

export interface EstadoEstrategia {
  estrategiaActiva: string;
  nombreActivo: string;
  descripcionActiva: string;
  estrategias: EstrategiaDisponible[];
  origen: string;
  ultimoCambio: UltimoCambioEstrategia | null;
}

export interface ResultadoCambioEstrategia {
  mensaje: string;
  estrategiaActiva: string;
  nombreActivo: string;
  cambioAplicado: boolean;
  ultimoCambio: UltimoCambioEstrategia | null;
}

// --- Observabilidad (feature 013): contratos de /api/admin/observabilidad ---

export type PeriodoObservabilidad = 7 | 30 | 90;

export interface MetricasEnVivo {
  inicio: string;
  rechazosSaldoInsuficiente: number;
  recalculosExitosos: number;
  recalculosFallidos: number;
  duracionUltimoRecalculoMs: number | null;
  duracionPromedioRecalculoMs: number | null;
  jugadoresCotizadosUltimoRecalculo: number | null;
  variacionPromedioUltimoRecalculo: number | null;
}

export interface DiaMercado {
  dia: string;
  ordenesCompra: number;
  ordenesVenta: number;
  emparejamientos: number;
  volumenCreditos: number;
}

export interface DiaCotizacion {
  dia: string;
  jugadoresCotizados: number;
  variacionPromedio: number | null;
}

export interface ResumenNegocio {
  dias: PeriodoObservabilidad;
  desde: string;
  hasta: string;
  enVivo: MetricasEnVivo;
  actual: {
    tokensEnCirculacion: number;
    estrategiaActiva: { codigo: string; nombre: string };
  };
  periodo: {
    ordenesCompra: number;
    ordenesVenta: number;
    emparejamientos: number;
    volumenCreditos: number;
    cotizacionesCalculadas: number;
    variacionPromedio: number | null;
  };
  serieMercado: DiaMercado[];
  serieCotizacion: DiaCotizacion[];
}

export interface EndpointRequests {
  metodo: string;
  uri: string;
  cantidad: number;
  erroresCliente: number;
  erroresServidor: number;
  latenciaMediaMs: number | null;
}

export interface ResumenTecnico {
  instante: string;
  salud: { estado: string; componentes: { nombre: string; estado: string }[] };
  requests: {
    total: number;
    latenciaMediaMs: number | null;
    tasaErrorCliente: number | null;
    tasaErrorServidor: number | null;
    endpoints: EndpointRequests[];
  };
  jvm: {
    memoriaHeapUsadaBytes: number | null;
    memoriaHeapMaximaBytes: number | null;
    threadsVivos: number | null;
    cpuProceso: number | null;
    cpuSistema: number | null;
    uptimeSegundos: number | null;
  };
  poolConexiones: {
    activas: number | null;
    inactivas: number | null;
    pendientes: number | null;
    maximas: number | null;
  };
}

// --- Rendimiento: contrato de /api/admin/observabilidad/rendimiento ---
// Latencias en ms, aproximadas por buckets de histograma y acumuladas desde el último reinicio.

export interface RendimientoGlobal {
  total: number;
  p50Ms: number | null;
  p95Ms: number | null;
  p99Ms: number | null;
  tasaErrorCliente: number | null;
  tasaErrorServidor: number | null;
}

export interface EndpointRendimiento {
  metodo: string;
  uri: string;
  cantidad: number;
  tasaErrorCliente: number | null;
  tasaErrorServidor: number | null;
  p50Ms: number | null;
  p95Ms: number | null;
  p99Ms: number | null;
}

export interface SlaRanking {
  objetivoP95Ms: number;
  p95Ms: number | null;
  proporcionDentroObjetivo: number | null;
  proporcionDentroUnSegundo: number | null;
  muestras: number;
  /** null cuando todavía no hay muestras del ranking. */
  cumple: boolean | null;
}

export interface CacheRanking {
  aciertos: number;
  fallos: number;
  /** null cuando la caché todavía no recibió consultas. */
  tasaAciertos: number | null;
  entradas: number | null;
}

export interface ResumenRendimiento {
  instante: string;
  global: RendimientoGlobal;
  endpoints: EndpointRendimiento[];
  slaRanking: SlaRanking;
  cacheRanking: CacheRanking;
}

export interface MuestraTecnica {
  instante: number;
  heapUsadoMb: number | null;
  cpuProceso: number | null;
  cpuSistema: number | null;
  conexionesActivas: number | null;
  conexionesPendientes: number | null;
}