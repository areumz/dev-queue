import { act, render, screen, within } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import Landing from "./page";

vi.mock("next/font/local", () => ({ default: () => ({ variable: "allo-var" }) }));
let status = "anon";
vi.mock("@/lib/session", () => ({ useSession: () => ({ status }) }));

type IOCallback = (entries: { isIntersecting: boolean; target: Element }[]) => void;
let observers: { cb: IOCallback; targets: Element[] }[] = [];

function mockEnv({ reduce, io = true }: { reduce: boolean; io?: boolean }) {
  vi.stubGlobal(
    "matchMedia",
    (q: string) => ({ matches: reduce && q.includes("reduce"), media: q, addEventListener() {}, removeEventListener() {} }),
  );
  if (io) {
    vi.stubGlobal(
      "IntersectionObserver",
      class {
        rec: { cb: IOCallback; targets: Element[] };
        constructor(cb: IOCallback) {
          this.rec = { cb, targets: [] };
          observers.push(this.rec);
        }
        observe(el: Element) {
          this.rec.targets.push(el);
        }
        unobserve() {}
        disconnect() {}
      },
    );
  } else {
    vi.stubGlobal("IntersectionObserver", undefined);
  }
}

const fire = (rec: { cb: IOCallback }, isIntersecting: boolean, target: Element) =>
  act(() => rec.cb([{ isIntersecting, target }]));
const scenes = () => document.querySelectorAll("[data-scene]");

beforeEach(() => {
  status = "anon";
  observers = [];
});
afterEach(() => vi.unstubAllGlobals());

describe("landing", () => {
  it("가입 링크는 /signup/, 로그인 링크는 /login/", () => {
    mockEnv({ reduce: false });
    render(<Landing />);
    expect(screen.getAllByRole("link", { name: "시작하기" })[0]).toHaveAttribute("href", "/signup/");
    expect(within(screen.getByRole("banner")).getByRole("link", { name: "로그인" })).toHaveAttribute("href", "/login/");
  });

  it("로그인한 사용자는 헤더에 내 큐로 링크가 보인다", () => {
    mockEnv({ reduce: false });
    status = "authed";
    render(<Landing />);
    expect(within(screen.getByRole("banner")).getByRole("link", { name: "내 큐로" })).toHaveAttribute("href", "/queue/");
    expect(within(screen.getByRole("banner")).queryByRole("link", { name: "로그인" })).toBeNull();
  });

  it("로그인 전에는 히어로·마무리 CTA가 시작하기(/signup/), 로그인하면 내 큐로(/queue/)", () => {
    mockEnv({ reduce: true });
    const { unmount } = render(<Landing />);
    expect(screen.getAllByRole("link", { name: "시작하기" })).toHaveLength(3);
    expect(screen.queryByRole("link", { name: "내 큐로" })).toBeNull();
    unmount();
    status = "authed";
    render(<Landing />);
    expect(screen.queryByRole("link", { name: "시작하기" })).toBeNull();
    const l = screen.getAllByRole("link", { name: "내 큐로" });
    expect(l).toHaveLength(3);
    l.forEach((a) => expect(a).toHaveAttribute("href", "/queue/"));
  });

  it("예시 표시가 있다", () => {
    mockEnv({ reduce: true });
    render(<Landing />);
    expect(screen.getByText("예시")).toBeInTheDocument();
    expect(screen.getByText(/^예시: /)).toBeInTheDocument();
  });

  it('크롬 확장 설치 버튼은 "곧 공개"이고 비활성이다', () => {
    mockEnv({ reduce: false });
    render(<Landing />);
    const b = screen.getByRole("button", { name: /크롬 확장 설치/ });
    expect(b).toBeDisabled();
    expect(b).toHaveTextContent("곧 공개");
  });

  it('03 장면에 "곧" 표시가 있다', () => {
    mockEnv({ reduce: false });
    render(<Landing />);
    const s3 = document.querySelector('[data-scene="3"]') as HTMLElement;
    expect(within(s3).getByText("곧")).toBeInTheDocument();
  });

  it("prefers-reduced-motion이면 장면이 처음부터 최종 상태(data-played=true)다", () => {
    mockEnv({ reduce: true });
    render(<Landing />);
    expect(scenes()).toHaveLength(3);
    scenes().forEach((s) => expect(s).toHaveAttribute("data-played", "true"));
    expect(observers).toHaveLength(0);
  });

  it("IntersectionObserver가 없으면 최종 상태를 보여 준다", () => {
    mockEnv({ reduce: false, io: false });
    render(<Landing />);
    scenes().forEach((s) => expect(s).toHaveAttribute("data-played", "true"));
  });

  it("장면은 화면에 들어올 때 한 번만 재생된다", () => {
    mockEnv({ reduce: false });
    render(<Landing />);
    const all = [...scenes()];
    all.forEach((s) => expect(s).toHaveAttribute("data-played", "false"));
    const rec = observers.find((o) => o.targets.includes(all[1]))!;
    fire(rec, false, all[1]);
    expect(all[1]).toHaveAttribute("data-played", "false");
    expect(all[1]).not.toHaveAttribute("data-armed");
    fire(rec, true, all[1]);
    expect(all[1]).toHaveAttribute("data-played", "true");
    expect(all[1]).toHaveAttribute("data-armed");
    expect(all[0]).toHaveAttribute("data-played", "false");
    fire(rec, false, all[1]);
    expect(all[1]).toHaveAttribute("data-played", "true");
  });

  it("제목만 Allo, 나머지는 기본 글꼴(font-sans)을 쓴다", () => {
    mockEnv({ reduce: true });
    const { container } = render(<Landing />);
    const h1 = screen.getByRole("heading", { level: 1 });
    expect(h1.className).toContain("--font-allo");
    const others = [...container.querySelectorAll("[class]")].filter((el) => !h1.contains(el) && el !== h1);
    others.forEach((el) => expect(el.getAttribute("class")).not.toContain("--font-allo"));
    expect(container.firstElementChild?.className).toContain("font-sans");
  });

  it("없는 지표·후기·로고 없이 콘텐츠라고 부른다", () => {
    mockEnv({ reduce: true });
    const { container } = render(<Landing />);
    expect(container.textContent).not.toMatch(/글을|글이|후기|명이|만\s*명/);
    expect(container.textContent).toContain("콘텐츠");
  });
});
