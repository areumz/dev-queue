"use client";

import { useEffect, useId, useRef, useState, type ReactNode, type RefObject } from "react";
import { createPortal } from "react-dom";

const FOCUSABLE = 'a[href],button:not([disabled]),input:not([disabled]),select:not([disabled]),textarea:not([disabled]),[tabindex]:not([tabindex="-1"])';

// 포털로 body에 그린다(조상의 overflow·transform에 안 갇히게). 열기 150ms/닫기 140ms는 불투명도만.
export function Dialog({
  open,
  onClose,
  title,
  children,
  initialFocusRef,
}: {
  open: boolean;
  onClose: () => void;
  title: string;
  children: ReactNode;
  initialFocusRef?: RefObject<HTMLElement | null>;
}) {
  const [mounted, setMounted] = useState(false);
  const [shown, setShown] = useState(false);
  const box = useRef<HTMLDivElement>(null);
  const titleRef = useRef<HTMLHeadingElement>(null);
  const titleId = useId();

  // 열 때는 한 프레임 뒤에 보이게(페이드 인), 닫을 때는 140ms 뒤에 내린다. setState는 콜백 안에서만.
  useEffect(() => {
    if (open) {
      const raf = requestAnimationFrame(() => {
        setMounted(true);
        setShown(true);
      });
      return () => cancelAnimationFrame(raf);
    }
    const t = setTimeout(() => {
      setShown(false);
      setMounted(false);
    }, 140);
    return () => clearTimeout(t);
  }, [open]);

  const initialRef = useRef(initialFocusRef);
  const onCloseRef = useRef(onClose);
  useEffect(() => {
    initialRef.current = initialFocusRef;
    onCloseRef.current = onClose;
  });

  // 열린 동안: 열기 전 요소 기억, 포커스를 안으로, 배경 스크롤 잠금, 닫히면 복원.
  useEffect(() => {
    if (!open) return;
    const prev = document.activeElement as HTMLElement | null;
    const prevOverflow = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    (initialRef.current?.current ?? titleRef.current)?.focus();
    return () => {
      document.body.style.overflow = prevOverflow;
      prev?.focus();
    };
  }, [open]);

  // 포커스가 body로 빠져도 Esc·Tab이 동작하도록 document에서 듣는다.
  useEffect(() => {
    if (!open) return;
    function onKeyDown(e: KeyboardEvent) {
      if (e.key === "Escape") {
        e.stopPropagation();
        onCloseRef.current();
        return;
      }
      const el = box.current;
      if (e.key !== "Tab" || !el) return;
      const items = Array.from(el.querySelectorAll<HTMLElement>(FOCUSABLE));
      const active = document.activeElement;
      if (!el.contains(active)) {
        e.preventDefault();
        (items[0] ?? titleRef.current)?.focus();
        return;
      }
      if (items.length === 0) {
        e.preventDefault();
        return;
      }
      const first = items[0];
      const last = items[items.length - 1];
      if (e.shiftKey && (active === first || active === titleRef.current || active === el)) {
        e.preventDefault();
        last.focus();
      } else if (!e.shiftKey && active === last) {
        e.preventDefault();
        first.focus();
      }
    }
    document.addEventListener("keydown", onKeyDown);
    return () => document.removeEventListener("keydown", onKeyDown);
  }, [open]);

  if (!open && !mounted) return null;

  return createPortal(
    <div
      className={`${open ? "" : "pointer-events-none "}fixed inset-0 z-50 flex items-center justify-center bg-scrim p-4 transition-opacity ${shown && open ? "opacity-100 duration-[150ms]" : "opacity-0 duration-[140ms]"}`}
      onMouseDown={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
      inert={!open}
    >
      <div
        ref={box}
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        tabIndex={-1}
        className="relative max-h-[calc(100vh-2rem)] w-full max-w-100 overflow-auto rounded-xl bg-bg p-6 shadow-popup outline-none"
      >
        <h2 id={titleId} ref={titleRef} tabIndex={-1} className="mb-3 text-lg font-bold text-ink outline-none">
          {title}
        </h2>
        {children}
      </div>
    </div>,
    document.body,
  );
}
