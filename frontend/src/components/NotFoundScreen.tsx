import Link from "next/link";

// embedded: 앱 안(AppShell의 main 안)에서는 main을 또 만들지 않고 화면 높이도 강제하지 않는다
export function NotFoundScreen({ embedded }: { embedded?: boolean }) {
  const Wrap = embedded ? "div" : "main";
  return (
    <Wrap className={`mx-auto flex ${embedded ? "py-24" : "min-h-screen"} max-w-[1200px] flex-col items-center justify-center gap-6 px-4 text-center`}>
      <h1 className="text-2xl font-bold text-ink">페이지를 찾을 수 없어요</h1>
      <Link
        href="/home/"
        className="inline-flex h-12 items-center rounded-lg bg-ink px-5 text-[15px] font-bold text-bg focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ink"
      >
        홈으로 가기
      </Link>
    </Wrap>
  );
}
