import { Cta } from "./Cta";

const items = [
  { n: "01", t: "Spring Security 세션 고정 공격 막기", d: "velog.io", s: "진행 중", on: true },
  { n: "02", t: "인덱스가 안 타는 쿼리 5가지", d: "tech.kakao.com", s: "대기", on: false },
  { n: "03", t: "Testcontainers로 통합 테스트", d: "youtube.com", s: "대기", on: false },
];

export function Hero() {
  return (
    <section className="flex flex-wrap items-center gap-12 pt-8 pb-24 lg:pt-12">
      <div className="flex min-w-0 flex-[1_1_460px] flex-col gap-6">
        <h1 className="font-[family-name:var(--font-allo),var(--font-pretendard),system-ui,sans-serif] text-[clamp(48px,7vw,88px)] leading-[0.98] font-bold tracking-[-0.02em] break-words text-land-white">
          Saved it.
          <br />
          <span className="text-land-accent">Now learn it.</span>
        </h1>
        <p className="max-w-[440px] text-lg leading-[1.65] text-land-ink-2">
          쌓아 두기만 한 콘텐츠와 읽다 만난 모르는 단어를 오늘 볼 순서로 정리해 줘요.
        </p>
        <div className="flex flex-wrap items-center gap-3">
          <Cta />
          <button
            type="button"
            disabled
            className="inline-flex min-h-12 cursor-not-allowed items-center gap-2 rounded-lg border border-land-line-2 px-5 text-[15px] text-land-ink-3"
          >
            크롬 확장 설치
            <span className="rounded-full border border-land-line-active px-2 text-xs text-land-accent">곧 공개</span>
          </button>
        </div>
      </div>
      <div className="flex min-w-0 flex-[1_1_420px] flex-col gap-2">
      <p className="m-0 text-sm text-land-ink-3">예시</p>
      <ol aria-label="정리된 큐 예시" className="m-0 flex list-none flex-col gap-2 p-0">
        {items.map((i) => (
          <li
            key={i.n}
            className={`flex items-center gap-4 rounded-xl border px-5 py-4 ${
              i.on ? "border-land-line-active bg-land-active" : "border-land-line bg-land-surface"
            }`}
          >
            <span className={`font-mono text-sm ${i.on ? "text-land-accent" : "text-land-ink-4"}`}>{i.n}</span>
            <span className="flex min-w-0 flex-col gap-1">
              <span className="text-base font-bold break-words text-land-title">{i.t}</span>
              <span className="text-[13px] text-land-ink-3">
                <span className="font-mono">{i.d}</span>
                <span className="ml-3">{i.s}</span>
              </span>
            </span>
          </li>
        ))}
      </ol>
      </div>
    </section>
  );
}
