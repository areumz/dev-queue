import type { ReactNode } from "react";
import { Logo } from "./Logo";
import { Scene } from "./Scene";

const rowBase = "flex gap-3 rounded-lg border px-4 py-3";
const card = "rounded-xl border border-land-line-2 bg-land-surface-2 p-6";
const mono = "font-mono";

function Soon({ chip, children }: { chip?: boolean; children: ReactNode }) {
  return (
    <span className="flex items-center gap-2 text-sm text-land-ink-3">
      {chip && <span className="rounded-full border border-land-line-active px-2 text-xs text-land-accent">곧</span>}
      {children}
    </span>
  );
}

function Copy({ n, title, body, note }: { n: string; title: ReactNode; body: string; note: ReactNode }) {
  return (
    <div className="flex min-w-0 flex-[1_1_360px] flex-col gap-4">
      <span aria-hidden="true" className="font-mono text-[clamp(72px,10vw,128px)] leading-[0.9] font-bold tracking-[-0.04em] text-land-accent">
        {n}
      </span>
      <h2 className="m-0 text-[clamp(28px,3.4vw,36px)] leading-[1.25] font-bold text-land-white">{title}</h2>
      <p className="m-0 text-[17px] leading-[1.7] text-land-ink-2">{body}</p>
      {note}
    </div>
  );
}

export function Scenes() {
  return (
    <section id="scenes" className="flex flex-col gap-32 border-t border-land-line pt-24 pb-32">
      <Scene n={1} className="flex flex-wrap items-center gap-12">
        <Copy
          n="01"
          title={<>읽던 페이지에서<br />한 번에 저장해요</>}
          body="버튼 하나로 지금 보는 콘텐츠가 큐 맨 아래에 번호를 받고 들어가요. 이미 저장한 콘텐츠면 알려 줘요."
          note={<Soon chip>크롬 확장과 함께 열려요</Soon>}
        />
        <div className="flex min-w-0 flex-[1_1_520px] flex-wrap items-stretch gap-4">
          <div className={`${card} relative min-h-[260px] min-w-0 flex-[1_1_260px]`}>
            <div className={`${mono} mb-3 text-xs text-land-ink-4`}>velog.io</div>
            <div className="mb-3 pr-14 text-lg leading-[1.4] font-bold break-words text-land-title">
              AI 시대에도 여전히 개발자에게 이해가 필요한 이유
            </div>
            <div className="mb-2 h-2 w-[92%] rounded bg-land-bar" />
            <div className="mb-2 h-2 w-[80%] rounded bg-land-bar" />
            <div className="h-2 w-[64%] rounded bg-land-bar" />
            <div aria-hidden="true" className="absolute top-4 right-4 flex size-11 items-center justify-center rounded-lg border border-land-accent bg-land-active">
              <Logo size={20} />
            </div>
          </div>
          <ol aria-label="저장 뒤의 큐" className="m-0 flex min-w-0 flex-[1_1_240px] list-none flex-col justify-center gap-2 p-0">
            <li className={`${rowBase} border-land-line bg-land-surface`}>
              <span className={`${mono} text-[13px] text-land-ink-4`}>01</span>
              <span className="min-w-0 text-sm break-words text-land-ink-soft">인덱스가 안 타는 쿼리 5가지</span>
            </li>
            <li className={`${rowBase} border-land-line bg-land-surface`}>
              <span className={`${mono} text-[13px] text-land-ink-4`}>02</span>
              <span className="min-w-0 text-sm break-words text-land-ink-soft">Testcontainers로 통합 테스트</span>
            </li>
            <li className={`land-rise ${rowBase} border-land-line-active bg-land-active`} style={{ "--d": "300ms" } as React.CSSProperties}>
              <span className={`${mono} text-[13px] text-land-accent`}>03</span>
              <span className="min-w-0 text-sm break-words text-land-white">AI 시대에도 여전히 개발자에게 이해가 필요한 이유</span>
            </li>
          </ol>
        </div>
      </Scene>

      <Scene n={2} className="flex flex-wrap-reverse items-center gap-12">
        <div className="flex min-w-0 flex-[1_1_520px] flex-wrap items-center gap-4">
          <div className={`${card} min-w-0 flex-[1_1_300px]`}>
            <p className="m-0 text-[17px] leading-[1.8] text-land-ink-soft">
              Make your payment API <span className="land-sweep rounded px-1 py-0.5 text-land-white">idempotent</span> so retries are safe.
            </p>
            <ul className="mt-4 mb-0 w-60 max-w-full list-none rounded-lg border border-land-line-2 bg-land-bg p-1.5">
              <li className="px-3 py-2 text-sm text-land-ink-3">복사</li>
              <li className="rounded-md bg-land-accent px-3 py-2 text-sm font-bold text-land-accent-ink">DevQueue에 단어 저장</li>
            </ul>
          </div>
          <div
            className="land-rise flex min-w-0 flex-[1_1_240px] flex-col gap-2 rounded-xl border border-land-line-active bg-land-active p-5"
            style={{ "--d": "300ms" } as React.CSSProperties}
          >
            <span className={`${mono} text-xl font-medium break-words text-land-white`}>idempotent</span>
            <span className="text-[15px] text-land-ink-soft">여러 번 해도 결과가 같은</span>
            <span className="text-sm leading-[1.6] text-land-ink-3">
              Make your payment API <span className="font-bold text-land-accent">idempotent</span> so retries are safe.
            </span>
            <span className="text-[13px] text-land-ink-3">toss.tech에서 저장</span>
          </div>
        </div>
        <Copy
          n="02"
          title={<>모르는 단어는<br />그 문장과 함께 남겨요</>}
          body="단어를 드래그해 우클릭하면 읽던 문장과 문맥에 맞는 뜻이 같이 저장돼요. 복습할 때는 뜻을 가리고 먼저 떠올려 봐요."
          note={<Soon chip>크롬 확장과 함께 열려요</Soon>}
        />
      </Scene>

      <Scene n={3} className="flex flex-wrap items-center gap-12">
        <Copy
          n="03"
          title={<>다 읽고 나면<br />다음 콘텐츠를 골라 줘요</>}
          body="방금 읽은 콘텐츠와 비슷한 콘텐츠를 보여 줘요. 이미 저장한 콘텐츠는 빼고요."
          note={<Soon chip>준비 중이에요</Soon>}
        />
        <div className="min-w-0 flex-[1_1_520px]">
          <div className="mb-3 text-sm break-words text-land-ink-3">예시: ‘Spring Security 세션 고정 공격 막기’와 비슷한 콘텐츠</div>
          <ul className="m-0 flex list-none flex-col gap-2 p-0">
            {[
              ["CSRF 토큰은 왜 필요할까", "developer.mozilla.org", "보안, 세션"],
              ["세션 vs JWT, 언제 무엇을", "velog.io", "인증, 세션"],
              ["쿠키 SameSite 속성 정리", "web.dev", "보안, 쿠키"],
            ].map(([t, d, tags], i) => (
              <li
                key={t}
                className="land-rise flex flex-col gap-1 rounded-lg border border-land-line bg-land-surface px-4 py-4"
                style={{ "--d": `${i * 100}ms` } as React.CSSProperties}
              >
                <span className="text-[15px] font-bold break-words text-land-title">{t}</span>
                <span className="text-[13px] break-words text-land-ink-3">
                  <span className={mono}>{d}</span>
                  <span className="ml-3">{tags}</span>
                </span>
              </li>
            ))}
          </ul>
        </div>
      </Scene>
    </section>
  );
}
