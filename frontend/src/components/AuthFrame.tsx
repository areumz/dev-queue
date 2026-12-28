import type { ReactNode } from "react";

// 로그인·가입 전용 틀. 사진 패널은 860px 아래에서 숨긴다(목업과 같음)
export function AuthFrame({ children }: { children: ReactNode }) {
  return (
    <div className="flex min-h-screen bg-bg text-ink">
      <div className="hidden min-[861px]:flex basis-[40%] max-w-[576px] shrink-0 p-5 box-border">
        <div
          className="flex-1 rounded-3xl overflow-hidden bg-[var(--panel)] bg-cover bg-no-repeat bg-[position:center_bottom] text-[var(--panel-ink)]"
          style={{ backgroundImage: "url(/login-hero.jpg)" }}
        >
          <div
            className="flex flex-col gap-8 px-9 pt-9 pb-[120px]"
            style={{ background: "linear-gradient(180deg, var(--scrim-a) 0%, var(--scrim-b) 60%, var(--scrim-c) 100%)" }}
          >
            <span className="flex items-center gap-2 text-[19px] font-bold">
              <svg width="22" height="22" viewBox="0 0 26 26" fill="none" aria-hidden="true">
                <rect x="2" y="4" width="22" height="4" rx="2" fill="var(--panel-accent)" />
                <rect x="2" y="11" width="16" height="4" rx="2" fill="var(--panel-ink)" opacity="0.55" />
                <rect x="2" y="18" width="10" height="4" rx="2" fill="var(--panel-ink)" opacity="0.3" />
              </svg>
              devqueue
            </span>
            <p className="m-0 text-[44px] font-bold leading-[1.1] tracking-[-0.03em]">
              Saved it.
              <br />
              <span className="text-[var(--panel-accent)]">Now learn it.</span>
            </p>
          </div>
        </div>
      </div>
      <main className="flex flex-1 items-center justify-center px-8 py-12 box-border min-w-0">{children}</main>
    </div>
  );
}

export const noticeBase = "flex gap-2 items-start rounded-lg px-4 py-3 text-sm leading-[1.5]";
