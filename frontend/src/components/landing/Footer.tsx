import { Cta } from "./Cta";

export function Footer() {
  return (
    <>
      <section className="flex flex-wrap items-center justify-between gap-6 border-t border-land-line py-16">
        <h2 className="m-0 text-[clamp(24px,3vw,32px)] font-bold text-land-white">오늘 첫 링크를 저장해 보세요</h2>
        <Cta />
      </section>
      <footer className="flex flex-wrap items-center justify-between gap-4 border-t border-land-line py-8 text-sm text-land-ink-3">
        <span>DevQueue</span>
        <a href="/privacy" className="land-focus inline-flex min-h-11 items-center px-2 hover:text-land-white">개인정보처리방침</a>
        <a href="/login/" className="land-focus inline-flex min-h-11 items-center px-2 hover:text-land-white">로그인</a>
      </footer>
    </>
  );
}
