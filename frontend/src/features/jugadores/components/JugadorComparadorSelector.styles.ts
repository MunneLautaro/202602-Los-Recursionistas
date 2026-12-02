export const jugadorComparadorSelectorStyles = {
  root: "relative grid gap-2",
  label: "text-sm font-medium text-[var(--text)]",
  input:
    "ui-input w-full disabled:cursor-not-allowed disabled:opacity-60",
  feedback: "text-xs text-[var(--muted)]",
  error: "text-xs text-[#FF5528]",
  results:
    "absolute top-full z-20 mt-2 grid max-h-64 w-full gap-1 overflow-y-auto rounded-2xl border border-[var(--border)] bg-[#0c0e15] p-1.5 shadow-2xl",
  result:
    "rounded-xl px-3 py-2.5 text-left text-sm text-[var(--text)] hover:bg-white/[0.06] hover:text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#DFFF00]",
} as const
