"use client";

import { useEffect, useState } from "react";

const R = 40;
const C = 2 * Math.PI * R;

// 처음 그릴 때 0에서 채우고, done이 바뀌면 같은 500ms로 채운다. reduced-motion은 전역 규칙이 즉시로 만든다.
export function Ring({ done, total }: { done: number; total: number }) {
  const t = Math.max(0, Number.isFinite(total) ? total : 0);
  const d = Math.max(0, Math.min(Number.isFinite(done) ? done : 0, t));
  const ratio = t > 0 ? d / t : 0;
  const [drawn, setDrawn] = useState(0);
  useEffect(() => {
    const raf = requestAnimationFrame(() => setDrawn(ratio));
    return () => cancelAnimationFrame(raf);
  }, [ratio]);

  return (
    <div role="img" aria-label={`오늘 완료 ${d}개, 목표 ${t}개`} className="relative size-28">
      <svg viewBox="0 0 100 100" className="size-full -rotate-90" aria-hidden="true">
        <circle cx="50" cy="50" r={R} fill="none" strokeWidth="10" className="stroke-seg" />
        <circle
          cx="50"
          cy="50"
          r={R}
          fill="none"
          strokeWidth="10"
          strokeLinecap="round"
          strokeDasharray={C}
          strokeDashoffset={C * (1 - drawn)}
          className="stroke-done transition-[stroke-dashoffset] duration-500 ease-out"
        />
      </svg>
      <span aria-hidden="true" className="absolute inset-0 flex items-center justify-center text-2xl font-bold text-ink">
        {d}
      </span>
    </div>
  );
}
