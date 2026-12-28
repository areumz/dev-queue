"use client";

import { useLayoutEffect, useRef, type ReactNode } from "react";

/**
 * 화면에 처음 들어올 때 한 번만 재생하는 장면.
 * 기본 마크업(서버 HTML, 스크립트 꺼짐, 모션 줄이기, IntersectionObserver 없음)이 최종 모습(data-played=true)이고,
 * 재생할 수 있을 때만(transition은 data-armed가 붙은 뒤에만 걸려서, 숨기는 순간에는 깜박임 없이 즉시 숨는다) DOM 속성을 false로 바꿨다가(state가 아니라 DOM 직접 수정: 다시 그려도 덮어쓰지 않는다) 화면에 들어오면 true로 돌린다.
 */
export function Scene({ n, children, className = "" }: { n: 1 | 2 | 3; children: ReactNode; className?: string }) {
  const ref = useRef<HTMLDivElement>(null);

  useLayoutEffect(() => {
    const el = ref.current;
    if (!el || typeof IntersectionObserver === "undefined") return;
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;
    el.dataset.played = "false";
    const io = new IntersectionObserver((entries) => {
      if (entries.some((e) => e.isIntersecting)) {
        el.dataset.armed = "";
        el.dataset.played = "true";
        io.disconnect();
      }
    }, { threshold: 0.15 });
    io.observe(el);
    return () => io.disconnect();
  }, []);

  return (
    <div ref={ref} data-scene={n} data-played="true" className={className}>
      {children}
    </div>
  );
}
