export const panelSlaRankingStyles = {
  marco: "flex flex-col gap-3 rounded-2xl border border-white/[0.06] bg-white/[0.02] p-4",
  cabecera: "flex flex-wrap items-center justify-between gap-2",
  titulo: "text-sm font-medium text-white/70",
  // Mismos tonos que TarjetaMetrica: positivo (mint), alerta (coral) y neutro.
  badgePositivo: "inline-flex items-center rounded-full border border-mint/40 bg-mint/10 px-3 py-1 text-xs font-semibold text-mint",
  badgeAlerta: "inline-flex items-center rounded-full border border-coral/40 bg-coral/10 px-3 py-1 text-xs font-semibold text-coral",
  badgeNeutro: "inline-flex items-center rounded-full border border-white/15 bg-white/[0.04] px-3 py-1 text-xs font-semibold text-white/70",
  tarjetas: "grid grid-cols-2 gap-3",
  nota: "text-xs text-white/60",
} as const;
