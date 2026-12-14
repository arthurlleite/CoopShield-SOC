import { useState, type ReactNode } from "react";

export interface TooltipState {
  x: number;
  y: number;
  content: ReactNode;
}

/** Tooltip flutuante simples para os graficos (posicionado pelo cursor). */
export function useTooltip() {
  const [tip, setTip] = useState<TooltipState | null>(null);
  const node = tip ? (
    <div
      className="viz-tooltip"
      role="status"
      style={{
        left: Math.min(tip.x + 14, window.innerWidth - 330),
        top: tip.y + 14,
      }}
    >
      {tip.content}
    </div>
  ) : null;
  return {
    node,
    show: (event: { clientX: number; clientY: number }, content: ReactNode) =>
      setTip({ x: event.clientX, y: event.clientY, content }),
    hide: () => setTip(null),
  };
}
