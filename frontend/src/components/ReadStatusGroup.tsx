"use client";

import { BookOpen, Check, Clock } from "lucide-react";
import type { KeyboardEvent } from "react";
import type { ReadStatus } from "@/lib/types";

const items = [
  { value: "WAITING", label: "대기", Icon: Clock },
  { value: "IN_PROGRESS", label: "진행 중", Icon: BookOpen },
  { value: "DONE", label: "완료", Icon: Check },
] as const;

export function ReadStatusGroup({
  value,
  onChange,
}: {
  value: ReadStatus;
  onChange: (next: ReadStatus) => void;
}) {
  function onKeyDown(e: KeyboardEvent<HTMLDivElement>) {
    const step = e.key === "ArrowRight" || e.key === "ArrowDown" ? 1 : e.key === "ArrowLeft" || e.key === "ArrowUp" ? -1 : 0;
    if (!step) return;
    e.preventDefault();
    const i = items.findIndex((x) => x.value === value);
    const next = items[(i + step + items.length) % items.length];
    onChange(next.value);
    e.currentTarget.querySelectorAll<HTMLElement>("[role=radio]")[items.indexOf(next)]?.focus();
  }

  return (
    <div role="radiogroup" aria-label="읽기 상태" onKeyDown={onKeyDown} className="inline-flex gap-1 p-1 rounded-[10px] bg-seg">
      {items.map(({ value: v, label, Icon }) => {
        const on = v === value;
        return (
          <button
            key={v}
            type="button"
            role="radio"
            aria-checked={on}
            tabIndex={on ? 0 : -1}
            onClick={() => onChange(v)}
            className={`inline-flex h-10 items-center gap-2 rounded-lg pl-3 pr-4 text-sm cursor-pointer transition-[background-color,color] duration-[120ms] ${
              on ? "bg-bg text-ink font-bold shadow-float" : "text-ink-3 font-medium hover:text-ink"
            }`}
          >
            <Icon size={16} aria-hidden="true" />
            {label}
          </button>
        );
      })}
    </div>
  );
}
