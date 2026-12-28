import { act, fireEvent, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { Article, ReadStatus } from "../../../lib/types";

const show = vi.fn();
vi.mock("../../../components/Toast", () => ({ useToast: () => ({ show }) }));
const articles = vi.fn();
const setStatus = vi.fn();
vi.mock("../../../lib/endpoints", () => ({
  articles: (...a: unknown[]) => articles(...a),
  setStatus: (...a: unknown[]) => setStatus(...a),
}));

import QueuePage from "./page";

const art = (id: number, status: ReadStatus, title = `제목${id}`): Article => ({
  id,
  title,
  url: `https://site${id}.com/p`,
  category: { code: "ETC", label: "기타" },
  memo: "",
  status,
  createdAt: "2026-01-01T00:00:00",
});

function deferred() {
  let resolve!: () => void;
  let reject!: (e: unknown) => void;
  const promise = new Promise<void>((res, rej) => {
    resolve = res;
    reject = rej;
  });
  return { promise, resolve, reject };
}

beforeEach(() => {
  show.mockClear();
  articles.mockReset();
  setStatus.mockReset();
});
afterEach(() => vi.useRealTimers());

describe("내 큐", () => {
  it("목록이 0개면 빈 상태와 링크 추가 버튼", async () => {
    articles.mockResolvedValue([]);
    render(<QueuePage />);
    expect(await screen.findByRole("link", { name: "링크 추가" })).toHaveAttribute("href", expect.stringMatching(/^\/add\/?$/));
  });

  it("탭 개수와 읽을 것 기본 탭, 진행 중이 먼저", async () => {
    articles.mockResolvedValue([art(1, "WAITING"), art(2, "DONE"), art(3, "IN_PROGRESS", "진행글")]);
    render(<QueuePage />);
    expect(await screen.findByRole("tab", { name: /읽을 것/ })).toHaveAttribute("aria-selected", "true");
    expect(screen.getByRole("tab", { name: /읽을 것/ })).toHaveTextContent("2");
    const links = screen.getAllByRole("link", { name: /제목|진행글/ });
    expect(links.map((l) => l.textContent)).toEqual(expect.arrayContaining(["진행글", "제목1"]));
    expect(links[0]).toHaveTextContent("진행글");
    expect(links[0]).toHaveAttribute("href", expect.stringMatching(/^\/article\/?\?id=3$/));
    expect(screen.queryByText("제목2")).toBeNull();
  });

  it("검색 결과가 없으면 조건 안내, createdAt이 null이어도 깨지지 않는다", async () => {
    const old = { ...art(1, "WAITING"), createdAt: null as unknown as string };
    articles.mockResolvedValue([old]);
    const user = userEvent.setup();
    render(<QueuePage />);
    await screen.findByText("제목1");
    await user.type(screen.getByRole("searchbox"), "zzz");
    expect(screen.getByText("조건에 맞는 콘텐츠가 없어요")).toBeInTheDocument();
  });

  it("카테고리를 고르면 서버 필터로 다시 받는다", async () => {
    articles.mockResolvedValue([art(1, "WAITING")]);
    const user = userEvent.setup();
    render(<QueuePage />);
    await screen.findByText("제목1");
    await user.click(screen.getByRole("button", { name: "AI" }));
    await waitFor(() => expect(articles).toHaveBeenLastCalledWith("AI"));
  });

  it("오류면 다시 시도 버튼", async () => {
    articles.mockRejectedValueOnce(new Error("x")).mockResolvedValueOnce([art(1, "WAITING")]);
    const user = userEvent.setup();
    render(<QueuePage />);
    await user.click(await screen.findByRole("button", { name: "다시 시도" }));
    expect(await screen.findByText("제목1")).toBeInTheDocument();
  });

  it("상태 클릭은 요청 전에 화면을 바꾸고 실패하면 되돌리고 토스트를 띄운다", async () => {
    articles.mockResolvedValue([art(1, "WAITING")]);
    const d = deferred();
    setStatus.mockReturnValue(d.promise);
    const user = userEvent.setup();
    render(<QueuePage />);
    await user.click(await screen.findByRole("button", { name: "대기, 눌러서 진행 중으로" }));
    expect(screen.getByRole("button", { name: "진행 중, 눌러서 완료로" })).toBeInTheDocument();
    expect(setStatus).toHaveBeenCalledWith(1, "IN_PROGRESS");
    await act(async () => {
      d.reject(new Error("fail"));
    });
    expect(await screen.findByRole("button", { name: "대기, 눌러서 진행 중으로" })).toBeInTheDocument();
    expect(show).toHaveBeenCalledTimes(1);
  });

  it("같은 행을 빠르게 두 번 눌러도 마지막 서버 응답 상태로 수렴한다(요청은 직렬)", async () => {
    articles.mockResolvedValue([art(1, "WAITING")]);
    const d1 = deferred();
    const d2 = deferred();
    setStatus.mockReturnValueOnce(d1.promise).mockReturnValueOnce(d2.promise);
    render(<QueuePage />);
    fireEvent.click(await screen.findByRole("button", { name: "대기, 눌러서 진행 중으로" }));
    fireEvent.click(screen.getByRole("button", { name: "진행 중, 눌러서 완료로" }));
    expect(screen.getByRole("button", { name: /^완료, 눌러서 대기로/ })).toBeInTheDocument();
    await act(async () => {});
    expect(setStatus).toHaveBeenCalledTimes(1);
    await act(async () => d1.resolve());
    expect(setStatus).toHaveBeenCalledTimes(2);
    expect(setStatus).toHaveBeenLastCalledWith(1, "DONE");
    await act(async () => d2.resolve());
    expect(screen.getByRole("button", { name: /^완료, 눌러서 대기로/ })).toBeInTheDocument();
  });

  it("앞 요청이 실패하면 뒤 요청은 보내지 않고 마지막 확정 상태로 되돌린다", async () => {
    articles.mockResolvedValue([art(1, "WAITING")]);
    const d1 = deferred();
    setStatus.mockReturnValueOnce(d1.promise);
    render(<QueuePage />);
    fireEvent.click(await screen.findByRole("button", { name: "대기, 눌러서 진행 중으로" }));
    fireEvent.click(screen.getByRole("button", { name: "진행 중, 눌러서 완료로" }));
    await act(async () => d1.reject(new Error("fail")));
    expect(setStatus).toHaveBeenCalledTimes(1);
    expect(screen.getByRole("button", { name: "대기, 눌러서 진행 중으로" })).toBeInTheDocument();
    expect(show).toHaveBeenCalledTimes(1);
  });

  it("완료 처리한 행은 읽을 것 탭에서 150ms 접힌 뒤 빠진다", async () => {
    articles.mockResolvedValue([art(1, "IN_PROGRESS", "곧완료"), art(2, "WAITING")]);
    setStatus.mockResolvedValue(undefined);
    vi.useFakeTimers({ shouldAdvanceTime: true });
    render(<QueuePage />);
    fireEvent.click(await screen.findByRole("button", { name: "진행 중, 눌러서 완료로" }));
    expect(screen.getByText("곧완료")).toBeInTheDocument();
    act(() => {
      vi.advanceTimersByTime(149);
    });
    expect(screen.getByText("곧완료")).toBeInTheDocument();
    act(() => {
      vi.advanceTimersByTime(1);
    });
    expect(screen.queryByText("곧완료")).toBeNull();
    expect(screen.getByText("제목2")).toBeInTheDocument();
  });

  it("긴 영문 한 단어 제목이 줄바꿈된다(overflow-wrap: anywhere 클래스)", async () => {
    const long = "a".repeat(200);
    articles.mockResolvedValue([art(1, "WAITING", long)]);
    render(<QueuePage />);
    const link = await screen.findByRole("link", { name: long });
    expect(link.className).toContain("[overflow-wrap:anywhere]");
  });

  it("devqueue:article-deleted 이벤트를 받으면 그 행을 지운다", async () => {
    articles.mockResolvedValue([art(1, "WAITING"), art(2, "WAITING")]);
    render(<QueuePage />);
    await screen.findByText("제목1");
    act(() => {
      window.dispatchEvent(new CustomEvent("devqueue:article-deleted", { detail: 1 }));
    });
    expect(screen.queryByText("제목1")).toBeNull();
    expect(screen.getByText("제목2")).toBeInTheDocument();
  });
});
