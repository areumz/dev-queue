import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { Article, HomeStats, ReadStatus, VocabularyListItem } from "../../../lib/types";

const show = vi.fn();
vi.mock("../../../components/Toast", () => ({ useToast: () => ({ show }) }));
let nickname: string | null = "아름";
vi.mock("../../../lib/session", () => ({ useSession: () => ({ me: { nickname, username: "areum" } }) }));
const homeStats = vi.fn();
const articles = vi.fn();
const vocabularies = vi.fn();
const setStatus = vi.fn();
vi.mock("../../../lib/endpoints", () => ({
  homeStats: () => homeStats(),
  articles: () => articles(),
  vocabularies: (...a: unknown[]) => vocabularies(...a),
  setStatus: (...a: unknown[]) => setStatus(...a),
}));

import HomePage from "./page";

const TODAY = "2026-12-27";
const stats = (days: HomeStats["days"], articlesTotal = 3): HomeStats => ({
  totals: { articles: articlesTotal, done: 0, words: 0 },
  streakDays: 0,
  days,
});
const art = (id: number, status: ReadStatus, title = `제목${id}`): Article => ({
  id,
  title,
  url: `https://site${id}.com/p`,
  category: { code: "ETC", label: "기타" },
  memo: "",
  status,
  createdAt: "2026-01-01T00:00:00",
});
const word = (id: number, w = `word${id}`): VocabularyListItem => ({
  id,
  word: w,
  meaning: `뜻${id}`,
  contextSentence: null,
  memorized: false,
  articleId: 1,
  createdAt: "2026-01-01T00:00:00",
  articleTitle: "t",
});
const ring = () => screen.getByRole("img", { name: /오늘 완료/ });

beforeEach(() => {
  vi.useFakeTimers({ toFake: ["Date"], now: new Date("2026-12-27T03:00:00Z") });
  nickname = "아름";
  show.mockClear();
  homeStats.mockReset().mockResolvedValue(stats([]));
  articles.mockReset().mockResolvedValue([art(1, "WAITING")]);
  vocabularies.mockReset().mockResolvedValue([]);
  setStatus.mockReset();
});
afterEach(() => vi.useRealTimers());

describe("홈", () => {
  it("done 5여도 링은 3/3", async () => {
    homeStats.mockResolvedValue(stats([{ date: TODAY, saved: 0, done: 5, newWords: 0 }]));
    render(<HomePage />);
    expect(await screen.findByRole("img", { name: "오늘 완료 3개, 목표 3개" })).toBeInTheDocument();
  });

  it("days에 오늘이 없으면 0/3이고 활동 없는 인사", async () => {
    homeStats.mockResolvedValue(stats([{ date: "2026-12-26", saved: 1, done: 2, newWords: 1 }]));
    render(<HomePage />);
    expect(await screen.findByRole("heading", { level: 1, name: "아름님, 오늘도 시작해볼까요?" })).toBeInTheDocument();
    expect(ring()).toHaveAccessibleName("오늘 완료 0개, 목표 3개");
  });

  it("서울 자정 직후(UTC 어제)에는 서울 날짜의 항목을 센다", async () => {
    vi.setSystemTime(new Date("2026-12-26T15:30:00Z"));
    homeStats.mockResolvedValue(
      stats([
        { date: "2026-12-26", saved: 0, done: 3, newWords: 0 },
        { date: "2026-12-27", saved: 0, done: 1, newWords: 0 },
      ]),
    );
    render(<HomePage />);
    expect(await screen.findByRole("img", { name: "오늘 완료 1개, 목표 3개" })).toBeInTheDocument();
  });

  it("시각이 null인 옛 데이터(done null)도 0으로 센다", async () => {
    homeStats.mockResolvedValue(stats([{ date: TODAY, saved: null, done: null, newWords: null }] as unknown as HomeStats["days"]));
    render(<HomePage />);
    expect(await screen.findByRole("img", { name: "오늘 완료 0개, 목표 3개" })).toBeInTheDocument();
  });

  it("오늘 활동이 있으면 격려 문구", async () => {
    homeStats.mockResolvedValue(stats([{ date: TODAY, saved: 0, done: 1, newWords: 0 }]));
    render(<HomePage />);
    expect(await screen.findByRole("heading", { level: 1, name: "아름님, 오늘 1개 끝냈어요" })).toBeInTheDocument();
  });

  it("닉네임이 null이면 null 글자 없이 인사한다", async () => {
    nickname = null;
    render(<HomePage />);
    const h = await screen.findByRole("heading", { level: 1 });
    expect(h).toHaveTextContent("오늘도 시작해볼까요?");
    expect(document.body.textContent).not.toMatch(/null|undefined/);
  });

  it("다음 차례는 5개까지, 오늘의 단어는 3개까지", async () => {
    articles.mockResolvedValue([1, 2, 3, 4, 5, 6, 7].map((i) => art(i, "WAITING")));
    vocabularies.mockResolvedValue([1, 2, 3, 4, 5].map((i) => word(i)));
    render(<HomePage />);
    const next = await screen.findByRole("region", { name: "다음 차례" });
    expect(within(next).getAllByRole("listitem")).toHaveLength(5);
    const words = screen.getByRole("region", { name: "오늘의 단어" });
    await waitFor(() => expect(within(words).getAllByRole("listitem")).toHaveLength(3));
    expect(vocabularies).toHaveBeenCalledWith({ memorized: false, sort: "NEWEST" });
  });

  it("세 요청은 병렬로 시작하고 블록마다 스켈레톤이 있다", () => {
    homeStats.mockReturnValue(new Promise(() => {}));
    articles.mockReturnValue(new Promise(() => {}));
    vocabularies.mockReturnValue(new Promise(() => {}));
    render(<HomePage />);
    expect(homeStats).toHaveBeenCalledTimes(1);
    expect(articles).toHaveBeenCalledTimes(1);
    expect(vocabularies).toHaveBeenCalledTimes(1);
    expect(document.querySelectorAll("[aria-busy='true']").length).toBe(3);
  });

  it("오늘의 단어 블록이 900px 이하에서 위로 온다", async () => {
    render(<HomePage />);
    const words = await screen.findByRole("region", { name: "오늘의 단어" });
    expect(words.className).toContain("max-[900px]:order-first");
  });

  it("긴 제목과 긴 단어도 줄바꿈 규칙을 가진다", async () => {
    articles.mockResolvedValue([art(1, "WAITING", "a".repeat(200))]);
    vocabularies.mockResolvedValue([word(1, "supercalifragilistic".repeat(5))]);
    render(<HomePage />);
    const w = await screen.findByText("supercalifragilistic".repeat(5));
    expect(w.className).toContain("[overflow-wrap:anywhere]");
    expect((await screen.findByRole("link", { name: "a".repeat(200) })).className).toContain("[overflow-wrap:anywhere]");
  });

  it("API 하나가 실패하면 그 블록만 오류+다시 시도, 나머지는 보인다", async () => {
    articles.mockRejectedValueOnce(new Error("x")).mockResolvedValue([art(1, "WAITING", "다시 온 글")]);
    vocabularies.mockResolvedValue([word(1)]);
    render(<HomePage />);
    const next = await screen.findByRole("region", { name: "다음 차례" });
    const retry = await within(next).findByRole("button", { name: "다시 시도" });
    expect(screen.getAllByRole("button", { name: "다시 시도" })).toHaveLength(1);
    expect(await screen.findByText("word1")).toBeInTheDocument();
    expect(ring()).toBeInTheDocument();
    await userEvent.setup({ advanceTimers: vi.advanceTimersByTime }).click(retry);
    expect(await screen.findByText("다시 온 글")).toBeInTheDocument();
    expect(homeStats).toHaveBeenCalledTimes(1);
    expect(vocabularies).toHaveBeenCalledTimes(1);
  });

  it("통계가 실패해도 다음 차례와 단어는 보인다", async () => {
    homeStats.mockRejectedValue(new Error("x"));
    vocabularies.mockResolvedValue([word(1)]);
    render(<HomePage />);
    expect(await screen.findByRole("button", { name: "다시 시도" })).toBeInTheDocument();
    expect(await screen.findByText("제목1")).toBeInTheDocument();
    expect(await screen.findByText("word1")).toBeInTheDocument();
  });

  it("언마운트 뒤 늦은 응답은 상태를 바꾸지 않는다", async () => {
    let resolve!: (v: HomeStats) => void;
    homeStats.mockReturnValue(new Promise<HomeStats>((r) => (resolve = r)));
    const err = vi.spyOn(console, "error").mockImplementation(() => {});
    const { unmount } = render(<HomePage />);
    unmount();
    resolve(stats([]));
    await Promise.resolve();
    expect(err).not.toHaveBeenCalled();
    err.mockRestore();
  });

  it("totals.articles 0이면 빈 홈: 맞춤 추천 시작하기 없고 링크 추가 링크 있음", async () => {
    homeStats.mockResolvedValue(stats([], 0));
    articles.mockResolvedValue([]);
    render(<HomePage />);
    expect(await screen.findByRole("heading", { level: 1, name: "아름님, 첫 링크를 저장해 볼까요?" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "링크 추가" })).toHaveAttribute("href", expect.stringMatching(/^\/add\/?$/));
    expect(screen.queryByText("맞춤 추천 시작하기")).toBeNull();
    expect(screen.queryByRole("region", { name: "다음 차례" })).toBeNull();
    expect(screen.queryByRole("img", { name: /오늘 완료/ })).toBeNull();
    expect(screen.getByRole("region", { name: "오늘의 단어" })).toBeInTheDocument();
  });

  it("둘러보기 문구가 어디에도 없다", async () => {
    render(<HomePage />);
    await screen.findByRole("region", { name: "다음 차례" });
    expect(document.body.textContent).not.toContain("둘러보기");
  });

  it("행의 상태 버튼은 서버에 반영하고 실패하면 되돌리고 토스트", async () => {
    setStatus.mockRejectedValue(new Error("x"));
    articles.mockResolvedValue([art(1, "WAITING")]);
    render(<HomePage />);
    const btn = await screen.findByRole("button", { name: "대기, 눌러서 진행 중으로" });
    await userEvent.setup({ advanceTimers: vi.advanceTimersByTime }).click(btn);
    expect(setStatus).toHaveBeenCalledWith(1, "IN_PROGRESS");
    await waitFor(() => expect(show).toHaveBeenCalled());
    expect(await screen.findByRole("button", { name: "대기, 눌러서 진행 중으로" })).toBeInTheDocument();
  });

  it("행 상태를 바꾸면 통계를 다시 받아 링과 인사가 갱신된다", async () => {
    homeStats
      .mockResolvedValueOnce(stats([{ date: TODAY, saved: 0, done: 0, newWords: 0 }]))
      .mockResolvedValue(stats([{ date: TODAY, saved: 0, done: 2, newWords: 0 }]));
    setStatus.mockResolvedValue(undefined);
    articles.mockResolvedValue([art(1, "IN_PROGRESS")]);
    render(<HomePage />);
    await userEvent.setup({ advanceTimers: vi.advanceTimersByTime }).click(await screen.findByRole("button", { name: "진행 중, 눌러서 완료로" }));
    expect(await screen.findByRole("img", { name: "오늘 완료 2개, 목표 3개" })).toBeInTheDocument();
    expect(homeStats).toHaveBeenCalledTimes(2);
  });
});
