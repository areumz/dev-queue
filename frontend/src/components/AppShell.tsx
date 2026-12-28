"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useEffect, useRef, useState, type ReactNode } from "react";
import { useSession } from "../lib/session";
import { Icon } from "./Icon";

const MENU = [
  { href: "/home/", label: "홈" },
  { href: "/queue/", label: "내 큐" },
  { href: "/vocab/", label: "단어장" },
];
const norm = (p: string) => p.replace(/\/+$/, "");
const focusRing = "focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ink";

export function AppShell({ children }: { children: ReactNode }) {
  const pathname = usePathname();
  const router = useRouter();
  const { me, logout } = useSession();
  const [open, setOpen] = useState(false);
  const trigger = useRef<HTMLButtonElement>(null);
  const wrap = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key !== "Escape") return;
      setOpen(false);
      trigger.current?.focus();
    };
    const onDown = (e: MouseEvent) => {
      if (!wrap.current?.contains(e.target as Node)) setOpen(false);
    };
    document.addEventListener("keydown", onKey);
    document.addEventListener("mousedown", onDown);
    return () => {
      document.removeEventListener("keydown", onKey);
      document.removeEventListener("mousedown", onDown);
    };
  }, [open]);

  const initial = [...(me?.nickname || me?.username || "")][0];
  const doLogout = async () => {
    try {
      await logout();
    } catch {
      // 서버 로그아웃이 실패해도 로그인 화면으로 보낸다
    } finally {
      setOpen(false);
      router.push("/login/");
    }
  };

  return (
    <>
      <header className="border-b border-line bg-bg">
        <div className="mx-auto grid max-w-[1200px] grid-cols-[minmax(0,1fr)_auto] [grid-template-areas:'logo_act'_'nav_nav'] items-center gap-x-3 px-4 pt-2 sm:flex sm:min-h-16 sm:gap-7 sm:px-8 sm:pt-0">
          <Link
            href="/home/"
            className={`flex min-h-12 items-center gap-2 text-[19px] font-bold text-ink [grid-area:logo] ${focusRing}`}
          >
            <svg width="22" height="22" viewBox="0 0 26 26" fill="none" aria-hidden="true">
              <rect x="2" y="4" width="22" height="4" rx="2" fill="var(--done)" />
              <rect x="2" y="11" width="16" height="4" rx="2" fill="var(--ink)" opacity="0.55" />
              <rect x="2" y="18" width="10" height="4" rx="2" fill="var(--ink)" opacity="0.3" />
            </svg>
            devqueue
          </Link>
          <nav aria-label="주요 메뉴" className="flex min-h-11 gap-1 [grid-area:nav] sm:self-stretch">
            {MENU.map((m) => {
              const current = norm(pathname) === norm(m.href);
              return (
                <Link
                  key={m.href}
                  href={m.href}
                  aria-current={current ? "page" : undefined}
                  className={`flex items-center border-b-2 px-3.5 text-[15px] ${focusRing} ${
                    current ? "border-ink font-bold text-ink" : "border-transparent text-ink-2"
                  }`}
                >
                  {m.label}
                </Link>
              );
            })}
          </nav>
          <div className="flex items-center justify-end gap-2.5 [grid-area:act] sm:flex-1">
            <Link
              href="/add/"
              className={`inline-flex h-11 items-center rounded-lg bg-ink px-4 text-[15px] font-bold text-bg transition-opacity duration-[120ms] active:opacity-80 ${focusRing}`}
            >
              링크 추가
            </Link>
            <div ref={wrap} className="relative">
              <button
                ref={trigger}
                type="button"
                aria-label="내 계정"
                aria-expanded={open}
                onClick={() => setOpen((o) => !o)}
                className={`size-11 cursor-pointer rounded-full border border-line bg-bg text-[15px] font-bold text-ink ${focusRing}`}
              >
                {initial || <Icon name="user" size={18} />}
              </button>
              {open && (
                <div className="absolute right-0 top-full z-50 mt-2 w-40 rounded-xl border border-line bg-bg p-1 shadow-popup">
                  <Link
                    href="/mypage/"
                    onClick={() => setOpen(false)}
                    className={`flex h-11 items-center rounded-lg px-3 text-sm text-ink hover:bg-hover ${focusRing}`}
                  >
                    마이페이지
                  </Link>
                  <button
                    type="button"
                    onClick={doLogout}
                    className={`flex h-11 w-full cursor-pointer items-center gap-2 rounded-lg px-3 text-sm text-ink hover:bg-hover ${focusRing}`}
                  >
                    <Icon name="log-out" size={16} />
                    로그아웃
                  </button>
                </div>
              )}
            </div>
          </div>
        </div>
      </header>
      <main className="mx-auto max-w-[1200px] px-4 py-8 sm:px-8">{children}</main>
    </>
  );
}
