export const comparadorCotizacionesStyles = {
  root: "grid gap-6",
  header: "grid gap-3",
  eyebrow: "ui-eyebrow flex items-center gap-3",
  controls: "ui-card grid gap-5 p-5 sm:p-6",
  selectors: "grid gap-4 md:grid-cols-2",
  selector: "min-w-0",
  actions: "flex flex-wrap items-end gap-3",
  periods: "grid gap-2",
  periodLabel: "text-sm font-medium text-[var(--text)]",
  periodGroup: "flex flex-wrap gap-2",
  periodButton:
    "rounded-full border border-[var(--border)] px-4 py-2 text-sm text-[var(--text)] transition hover:border-[#DFFF00]/60 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#DFFF00]",
  periodSelected:
    "border-[#DFFF00] bg-[#DFFF00] font-semibold text-[#262425] hover:bg-[#DFFF00]",
  addButton:
    "rounded-full border border-[#6952D1]/60 px-4 py-2 text-sm font-medium text-white transition hover:bg-[#6952D1]/20 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#6952D1]",
  removeButton:
    "rounded-full border border-[var(--border)] px-4 py-2 text-sm text-[var(--text)] hover:border-[#FF5528]/60 hover:text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#FF5528]",
  compareButton:
    "rounded-full bg-[#DFFF00] px-5 py-2.5 text-sm font-semibold text-[#262425] transition hover:brightness-95 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#DFFF00] focus-visible:ring-offset-2 focus-visible:ring-offset-[#262425] disabled:cursor-not-allowed disabled:opacity-50",
  alert:
    "rounded-2xl border border-[#FF5528]/40 bg-[#FF5528]/10 p-4 text-sm text-white",
  results: "grid gap-5",
  summaries: "grid gap-3 sm:grid-cols-2 lg:grid-cols-3",
  summary: "ui-card grid gap-2 border-l-4 p-4",
  summaryName: "font-semibold text-[var(--text-h)]",
  summaryValue: "text-xl font-semibold tabular-nums text-[var(--text-h)]",
  summaryChange: "text-sm tabular-nums text-[var(--text)]",
  empty: "ui-card p-6 text-center text-sm text-[var(--text)]",
  chart: "ui-card grid gap-4 p-4 sm:p-6",
  legend: "flex flex-wrap gap-x-5 gap-y-2",
  legendItem: "inline-flex items-center gap-2 text-sm text-[var(--text)]",
  legendDot: "h-2.5 w-2.5 rounded-full",
  chartArea: "h-80 min-w-0 sm:h-96",
} as const
