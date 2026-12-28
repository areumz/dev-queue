import { act, fireEvent, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { VocabularyListItem } from "../../../lib/types";

const show = vi.fn();
vi.mock("../../../components/Toast", () => ({ useToast: () => ({ show }) }));
const vocabularies = vi.fn();
const toggleWord = vi.fn();
const deleteWord = vi.fn();
vi.mock("../../../lib/endpoints", () => ({
  vocabularies: (...a: unknown[]) => vocabularies(...a),
  toggleWord: (...a: unknown[]) => toggleWord(...a),
  deleteWord: (...a: unknown[]) => deleteWord(...a),
}));

import VocabPage from "./page";

const w = (id: number, word: string, meaning = `뜻${id}`, memorized = false): VocabularyListItem => ({
  id,
  word,
  meaning,
  contextSentence: null,
  memorized,
  articleId: 7,
  articleTitle: `출처${id}`,
  createdAt: "2026-01-01T00:00:00",
});

function deferred<T>() {
  let resolve!: (v: T) => void;
  let reject!: (e: unknown) => void;
  const promise = new Promise<T>((res, rej) => {
    resolve = res;
    reject = rej;
  });
  return { promise, resolve, reject };
}

beforeEach(() => {
  show.mockClear();
  vocabularies.mockReset();
  toggleWord.mockReset();
  deleteWord.mockReset();
  localStorage.clear();
});
afterEach(() => vi.useRealTimers());

describe("단어장", () => {
  it("처음에는 암기중 목록을 받는다", async () => {
    vocabularies.mockResolvedValue([w(1, "alpha")]);
    render(<VocabPage />);
    await screen.findByText("alpha");
    expect(vocabularies).toHaveBeenLastCalledWith({ memorized: false, q: "", sort: "NEWEST" });
    expect(screen.getByRole("link", { name: "출처1" })).toHaveAttribute("href", expect.stringMatching(/^\/article\/?\?id=7$/));
  });

  it("탭을 바꾸면 memorized 파라미터가 바뀐 요청이 나간다", async () => {
    vocabularies.mockResolvedValue([w(1, "alpha")]);
    const user = userEvent.setup();
    render(<VocabPage />);
    await screen.findByText("alpha");
    await user.click(screen.getByRole("tab", { name: /암기 완료/ }));
    await waitFor(() => expect(vocabularies).toHaveBeenLastCalledWith(expect.objectContaining({ memorized: true })));
  });

  it("정렬을 바꾸면 sort가 바뀐 요청이 나간다", async () => {
    vocabularies.mockResolvedValue([w(1, "alpha")]);
    const user = userEvent.setup();
    render(<VocabPage />);
    await screen.findByText("alpha");
    await user.selectOptions(screen.getByRole("combobox", { name: "정렬" }), "ALPHA");
    await waitFor(() => expect(vocabularies).toHaveBeenLastCalledWith(expect.objectContaining({ sort: "ALPHA" })));
  });

  it("검색은 300ms 디바운스 뒤 q를 보낸다(가짜 타이머)", async () => {
    vi.useFakeTimers();
    vocabularies.mockResolvedValue([w(1, "alpha")]);
    render(<VocabPage />);
    await act(async () => {});
    expect(vocabularies).toHaveBeenCalledTimes(1);
    fireEvent.change(screen.getByRole("searchbox"), { target: { value: "ab" } });
    await act(async () => {
      vi.advanceTimersByTime(299);
    });
    expect(vocabularies).toHaveBeenCalledTimes(1);
    await act(async () => {
      vi.advanceTimersByTime(1);
    });
    expect(vocabularies).toHaveBeenCalledTimes(2);
    expect(vocabularies).toHaveBeenLastCalledWith(expect.objectContaining({ q: "ab" }));
  });

  it("앞선 느린 응답이 뒤의 빠른 응답을 덮지 않는다", async () => {
    const slow = deferred<VocabularyListItem[]>();
    vocabularies.mockReturnValueOnce(Promise.resolve([w(1, "alpha")])).mockReturnValueOnce(slow.promise).mockResolvedValueOnce([w(3, "fast")]);
    const user = userEvent.setup();
    render(<VocabPage />);
    await screen.findByText("alpha");
    await user.click(screen.getByRole("tab", { name: /암기 완료/ }));
    await user.click(screen.getByRole("tab", { name: /암기중/ }));
    await screen.findByText("fast");
    await act(async () => slow.resolve([w(2, "slow")]));
    expect(screen.queryByText("slow")).toBeNull();
    expect(screen.getByText("fast")).toBeInTheDocument();
  });

  it("뜻 가리기를 켜면 뜻이 사라지고 뜻 보기로 한 단어만 공개된다", async () => {
    vocabularies.mockResolvedValue([w(1, "alpha"), w(2, "beta")]);
    const user = userEvent.setup();
    render(<VocabPage />);
    await screen.findByText("alpha");
    await user.click(screen.getByRole("switch", { name: /뜻 가리기/ }));
    expect(screen.queryByText("뜻1")).toBeNull();
    expect(screen.queryByText("뜻2")).toBeNull();
    const buttons = screen.getAllByRole("button", { name: /뜻 보기/ });
    expect(buttons).toHaveLength(2);
    await user.click(buttons[0]);
    expect(screen.getByText("뜻1")).toBeInTheDocument();
    expect(screen.queryByText("뜻2")).toBeNull();
    expect(screen.getAllByRole("button", { name: /뜻 보기/ })).toHaveLength(1);
  });

  it("뜻 가리기 설정이 새로 열어도 유지된다", async () => {
    vocabularies.mockResolvedValue([w(1, "alpha")]);
    const user = userEvent.setup();
    const first = render(<VocabPage />);
    await screen.findByText("alpha");
    await user.click(screen.getByRole("switch", { name: /뜻 가리기/ }));
    expect(localStorage.getItem("devqueue.hideMeaning")).toBe("true");
    first.unmount();
    render(<VocabPage />);
    await screen.findByText("alpha");
    expect(screen.getByRole("switch", { name: /뜻 가리기/ })).toHaveAttribute("aria-checked", "true");
    expect(screen.queryByText("뜻1")).toBeNull();
  });

  it("저장소를 못 써도 깨지지 않는다", async () => {
    vocabularies.mockResolvedValue([w(1, "alpha")]);
    const spy = vi.spyOn(Storage.prototype, "getItem").mockImplementation(() => {
      throw new Error("blocked");
    });
    render(<VocabPage />);
    expect(await screen.findByText("alpha")).toBeInTheDocument();
    spy.mockRestore();
  });

  it("목록이 0개면 빈 상태", async () => {
    vocabularies.mockResolvedValue([]);
    render(<VocabPage />);
    expect(await screen.findByText("암기중인 단어가 없어요")).toBeInTheDocument();
  });

  it('검색 결과가 0개면 "검색 결과가 없어요"', async () => {
    vi.useFakeTimers();
    vocabularies.mockResolvedValueOnce([w(1, "alpha")]).mockResolvedValueOnce([]);
    render(<VocabPage />);
    await act(async () => {});
    fireEvent.change(screen.getByRole("searchbox"), { target: { value: "zzz" } });
    await act(async () => {
      vi.advanceTimersByTime(300);
    });
    expect(screen.getByText("검색 결과가 없어요")).toBeInTheDocument();
  });

  it("목록을 못 받으면 오류와 다시 시도", async () => {
    vocabularies.mockRejectedValueOnce(new Error("x")).mockResolvedValueOnce([w(1, "alpha")]);
    const user = userEvent.setup();
    render(<VocabPage />);
    await user.click(await screen.findByRole("button", { name: "다시 시도" }));
    expect(await screen.findByText("alpha")).toBeInTheDocument();
  });

  it("암기 토글은 서버 성공 뒤 현재 탭에서 빠지고, 진행 중에는 다시 누를 수 없다", async () => {
    vocabularies.mockResolvedValueOnce([w(1, "alpha"), w(2, "beta")]).mockResolvedValue([w(2, "beta")]);
    const d = deferred<void>();
    toggleWord.mockReturnValue(d.promise);
    const user = userEvent.setup();
    render(<VocabPage />);
    await screen.findByText("alpha");
    const btn = screen.getByRole("button", { name: "alpha 암기 완료로 표시" });
    await user.click(btn);
    expect(btn).toBeDisabled();
    expect(btn).toHaveAttribute("aria-pressed", "true");
    await user.click(btn);
    expect(toggleWord).toHaveBeenCalledTimes(1);
    await act(async () => d.resolve());
    expect(screen.queryByText("alpha")).toBeNull();
    expect(screen.getByText("beta")).toBeInTheDocument();
  });

  it("암기 토글이 실패하면 되돌리고 토스트", async () => {
    vocabularies.mockResolvedValue([w(1, "alpha")]);
    toggleWord.mockRejectedValue(new Error("x"));
    const user = userEvent.setup();
    render(<VocabPage />);
    await screen.findByText("alpha");
    await user.click(screen.getByRole("button", { name: "alpha 암기 완료로 표시" }));
    await waitFor(() => expect(show).toHaveBeenCalled());
    const btn = screen.getByRole("button", { name: "alpha 암기 완료로 표시" });
    expect(btn).toHaveAttribute("aria-pressed", "false");
    expect(btn).not.toBeDisabled();
  });

  it("삭제는 확인 없이 지우고 토스트", async () => {
    vocabularies.mockResolvedValueOnce([w(1, "alpha")]).mockResolvedValue([]);
    deleteWord.mockResolvedValue(undefined);
    const user = userEvent.setup();
    render(<VocabPage />);
    await screen.findByText("alpha");
    await user.click(screen.getByRole("button", { name: "alpha 삭제" }));
    await waitFor(() => expect(screen.queryByText("alpha")).toBeNull());
    expect(deleteWord).toHaveBeenCalledWith(1);
    expect(show).toHaveBeenCalled();
  });

  it("토글 도중 목록 응답이 오고 토글이 실패하면 단어가 돌아오고 토스트", async () => {
    const d = deferred<void>();
    toggleWord.mockReturnValue(d.promise);
    vocabularies.mockResolvedValue([w(1, "alpha")]);
    const user = userEvent.setup();
    render(<VocabPage />);
    await screen.findByText("alpha");
    await user.click(screen.getByRole("button", { name: "alpha 암기 완료로 표시" }));
    fireEvent.change(screen.getByRole("searchbox"), { target: { value: "a" } });
    await waitFor(() => expect(vocabularies).toHaveBeenCalledTimes(2));
    await waitFor(() => expect(screen.queryByText("alpha")).toBeNull());
    await act(async () => d.reject(new Error("x")));
    expect(await screen.findByText("alpha")).toBeInTheDocument();
    expect(show).toHaveBeenCalled();
  });

  it("삭제 도중 목록 응답이 오고 삭제가 실패하면 단어가 돌아오고 토스트", async () => {
    const d = deferred<void>();
    deleteWord.mockReturnValue(d.promise);
    vocabularies.mockResolvedValue([w(1, "alpha")]);
    const user = userEvent.setup();
    render(<VocabPage />);
    await screen.findByText("alpha");
    await user.click(screen.getByRole("button", { name: "alpha 삭제" }));
    fireEvent.change(screen.getByRole("searchbox"), { target: { value: "a" } });
    await waitFor(() => expect(vocabularies).toHaveBeenCalledTimes(2));
    await waitFor(() => expect(screen.queryByText("alpha")).toBeNull());
    await act(async () => d.reject(new Error("x")));
    expect(await screen.findByText("alpha")).toBeInTheDocument();
    expect(show).toHaveBeenCalled();
  });

  it("토글 성공 전에 시작한 낡은 목록 요청이 뒤늦게 와도 단어가 다시 나타나지 않는다", async () => {
    const stale = deferred<VocabularyListItem[]>();
    vocabularies
      .mockResolvedValueOnce([w(1, "alpha"), w(2, "beta")])
      .mockReturnValueOnce(stale.promise)
      .mockResolvedValue([w(2, "beta")]);
    toggleWord.mockResolvedValue(undefined);
    render(<VocabPage />);
    await screen.findByText("alpha");
    fireEvent.change(screen.getByRole("searchbox"), { target: { value: "a" } });
    await waitFor(() => expect(vocabularies).toHaveBeenCalledTimes(2));
    // 낡은 요청이 아직 안 끝난 채로 토글이 성공한다
    fireEvent.click(screen.getByRole("button", { name: "alpha 암기 완료로 표시" }));
    await act(async () => {});
    await act(async () => stale.resolve([w(1, "alpha"), w(2, "beta")]));
    expect(screen.queryByText("alpha")).toBeNull();
    expect(screen.getByText("beta")).toBeInTheDocument();
  });

  it("암기 완료 탭이 비면 따로 안내한다", async () => {
    vocabularies.mockResolvedValueOnce([w(1, "alpha")]).mockResolvedValueOnce([]);
    const user = userEvent.setup();
    render(<VocabPage />);
    await screen.findByText("alpha");
    await user.click(screen.getByRole("tab", { name: /암기 완료/ }));
    expect(await screen.findByText("아직 외운 단어가 없어요")).toBeInTheDocument();
  });

  it("긴 단어와 뜻도 줄바꿈 클래스를 가진다", async () => {
    vocabularies.mockResolvedValue([w(1, "x".repeat(80), "y".repeat(120))]);
    render(<VocabPage />);
    expect(await screen.findByText("y".repeat(120))).toHaveClass("[overflow-wrap:anywhere]");
  });
});
