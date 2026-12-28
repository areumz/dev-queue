import Link from "next/link";
import type { ReactNode } from "react";

// 계정 안내 화면 틀: 왼쪽 위 로고만, 내용은 가운데 한 줄(사진 패널 없음)
export function CenterFrame({ children }: { children: ReactNode }) {
  return (
    <div className="relative flex min-h-screen bg-bg text-ink">
      <Link href="/" className="absolute z-10 top-7 left-8 flex items-center gap-2 text-[19px] font-bold text-ink no-underline">
        <svg width="22" height="22" viewBox="0 0 26 26" fill="none" aria-hidden="true">
          <rect x="2" y="4" width="22" height="4" rx="2" fill="var(--done)" />
          <rect x="2" y="11" width="16" height="4" rx="2" fill="var(--ink-3)" opacity="0.55" />
          <rect x="2" y="18" width="10" height="4" rx="2" fill="var(--ink-3)" opacity="0.3" />
        </svg>
        devqueue
      </Link>
      <main className="flex flex-1 items-center justify-center px-8 py-12 box-border min-w-0">
        <div className="w-full max-w-[360px] flex flex-col gap-5">{children}</div>
      </main>
    </div>
  );
}

export const heading = "m-0 text-[28px] font-bold leading-[1.3] break-keep text-balance";
export const bodyText = "m-0 text-[15px] leading-[1.6] text-ink-2 break-keep";
export const linkPrimary =
  "inline-flex items-center justify-center h-12 rounded-lg bg-ink text-bg text-[15px] font-bold no-underline transition-opacity duration-[120ms] active:opacity-80";
export const linkSecondary =
  "inline-flex items-center justify-center h-12 rounded-lg border border-line-input bg-bg text-ink text-[15px] font-bold no-underline transition-opacity duration-[120ms] active:opacity-80";
