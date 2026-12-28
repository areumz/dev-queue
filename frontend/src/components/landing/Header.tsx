"use client";

import Link from "next/link";
import { useSession } from "@/lib/session";
import { Logo } from "./Logo";

const nav = "land-focus inline-flex min-h-11 items-center px-3 text-[15px] text-land-ink-2 hover:text-land-white";
export const primaryLink =
  "land-focus inline-flex min-h-12 items-center rounded-lg bg-land-accent px-6 text-base font-bold text-land-accent-ink transition-opacity duration-[120ms] active:opacity-80";

export function Header() {
  const { status } = useSession();
  return (
    <header className="flex flex-wrap items-center justify-between gap-4 py-6">
      <Link href="/" className="land-focus flex items-center gap-2 text-xl font-bold text-land-white">
        <Logo />
        devqueue
      </Link>
      <nav aria-label="주요 메뉴" className="flex flex-wrap items-center gap-1">
        <a href="#scenes" className={nav}>기능</a>
        {status === "authed" ? (
          <a href="/queue/" className={`${primaryLink} min-h-11 px-5 text-[15px]`}>내 큐로</a>
        ) : (
          <>
            <a href="/login/" className={nav}>로그인</a>
            <a href="/signup/" className={`${primaryLink} min-h-11 px-5 text-[15px]`}>시작하기</a>
          </>
        )}
      </nav>
    </header>
  );
}
