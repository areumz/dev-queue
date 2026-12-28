"use client";

import { useId, type KeyboardEvent } from "react";
import type { Category } from "../lib/types";

export const CATS: { code: Category; label: string }[] = [
  { code: "DEV_DOC", label: "개발문서" },
  { code: "AI", label: "AI" },
  { code: "JOB", label: "채용정보" },
  { code: "ETC", label: "기타" },
];

// 라디오 그룹. 화살표 키로 옮긴다. 링크 추가와 콘텐츠 수정이 함께 쓴다.
export function CategoryPicker({ value, onChange, error }: { value: Category | null; onChange: (c: Category) => void; error?: string }) {
  const labelId = useId();

  function onKeyDown(e: KeyboardEvent<HTMLDivElement>) {
    const step = e.key === "ArrowRight" || e.key === "ArrowDown" ? 1 : e.key === "ArrowLeft" || e.key === "ArrowUp" ? -1 : 0;
    if (!step) return;
    e.preventDefault();
    const i = CATS.findIndex((c) => c.code === value);
    const n = CATS[(i + step + CATS.length) % CATS.length];
    onChange(n.code);
    e.currentTarget.querySelectorAll<HTMLElement>("[role=radio]")[CATS.indexOf(n)]?.focus();
  }

  return (
    <div className="flex flex-col gap-2 text-sm font-medium">
      <span id={labelId}>
        카테고리<span className="ml-2 text-[13px] text-danger">필수</span>
      </span>
      <div
        role="radiogroup"
        aria-labelledby={labelId}
        aria-invalid={error ? true : undefined}
        onKeyDown={onKeyDown}
        className="inline-flex flex-wrap gap-1 self-start rounded-[10px] bg-seg p-1"
      >
        {CATS.map((c, i) => {
          const on = c.code === value;
          return (
            <button
              key={c.code}
              type="button"
              role="radio"
              aria-checked={on}
              tabIndex={on || (value === null && i === 0) ? 0 : -1}
              onClick={() => onChange(c.code)}
              className={`h-10 cursor-pointer rounded-lg px-4 text-sm transition-[background-color,color] duration-[120ms] ${
                on ? "bg-bg font-bold text-ink shadow-float" : "font-medium text-ink-3 hover:text-ink"
              }`}
            >
              {c.label}
            </button>
          );
        })}
      </div>
      {error && (
        <span role="alert" className="text-[13px] font-normal text-danger-ink">
          {error}
        </span>
      )}
    </div>
  );
}
