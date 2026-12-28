"use client";

import { useRef } from "react";

type Tab = { key: string; label: string; count?: number };

export function FilterTabs({ tabs, value, onChange }: { tabs: Tab[]; value: string; onChange: (key: string) => void }) {
  const refs = useRef<(HTMLButtonElement | null)[]>([]);

  function onKeyDown(e: React.KeyboardEvent, i: number) {
    const d = e.key === "ArrowRight" ? 1 : e.key === "ArrowLeft" ? -1 : 0;
    if (!d) return;
    e.preventDefault();
    const n = (i + d + tabs.length) % tabs.length;
    onChange(tabs[n].key);
    refs.current[n]?.focus();
  }

  return (
    <div role="tablist" className="flex gap-1 overflow-x-auto border-b border-line">
      {tabs.map((t, i) => {
        const on = t.key === value;
        return (
          <button
            key={t.key}
            ref={(el) => {
              refs.current[i] = el;
            }}
            type="button"
            role="tab"
            aria-selected={on}
            tabIndex={on ? 0 : -1}
            onClick={() => onChange(t.key)}
            onKeyDown={(e) => onKeyDown(e, i)}
            className={`inline-flex min-h-11 shrink-0 cursor-pointer items-center gap-1 border-b-2 px-3 text-sm font-bold transition-colors duration-[120ms] ${on ? "border-ink text-ink" : "border-transparent text-ink-3 hover:text-ink"}`}
          >
            {t.label}
            {t.count !== undefined && <span className="font-medium">{t.count}</span>}
          </button>
        );
      })}
    </div>
  );
}
