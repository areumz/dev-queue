import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "../../../lib/api";
import type { Article, Vocabulary } from "../../../lib/types";

const show = vi.fn();
const push = vi.fn();
let search = "id=7";
vi.mock("../../../components/Toast", () => ({ useToast: () => ({ show }) }));
vi.mock("next/navigation", () => ({
  useRouter: () => ({ push }),
  useSearchParams: () => new URLSearchParams(search),
}));
const article = vi.fn();
const articleWords = vi.fn();
const setStatus = vi.fn();
const setMemo = vi.fn();
const addWord = vi.fn();
const toggleWord = vi.fn();
const deleteWord = vi.fn();
const deleteArticle = vi.fn();
const updateArticle = vi.fn();
vi.mock("../../../lib/endpoints", () => ({
  article: (...a: unknown[]) => article(...a),
  articleWords: (...a: unknown[]) => articleWords(...a),
  setStatus: (...a: unknown[]) => setStatus(...a),
  setMemo: (...a: unknown[]) => setMemo(...a),
  addWord: (...a: unknown[]) => addWord(...a),
  toggleWord: (...a: unknown[]) => toggleWord(...a),
  deleteWord: (...a: unknown[]) => deleteWord(...a),
  deleteArticle: (...a: unknown[]) => deleteArticle(...a),
  updateArticle: (...a: unknown[]) => updateArticle(...a),
}));

import ArticlePage from "./page";

const art = (o: Partial<Article> = {}): Article => ({
  id: 7,
  title: "긴 제목",
  url: "https://velog.io/@a/b",
  category: { code: "DEV_DOC", label: "개발문서" },
  memo: "처음 메모",
  status: "IN_PROGRESS",
  createdAt: "2026-01-01T00:00:00",
  ...o,
});
const word = (id: number, w: string, o: Partial<Vocabulary> = {}): Vocabulary => ({
  id,
  word: w,
  meaning: `${w} 뜻`,
  contextSentence: null,
  memorized: false,
  articleId: 7,
  createdAt: "2026-01-01T00:00:00",
  ...o,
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
  search = "id=7";
  [show, push, article, articleWords, setStatus, setMemo, addWord, toggleWord, deleteWord, deleteArticle, updateArticle].forEach((m) => m.mockReset());
  article.mockResolvedValue(art());
  articleWords.mockResolvedValue([]);
});

const radio = (name: string) => screen.findByRole("radio", { name });

describe("콘텐츠 상세", () => {
  it("id가 없으면 요청 없이 404 화면", async () => {
    search = "";
    render(<ArticlePage />);
    expect(await screen.findByText("페이지를 찾을 수 없어요")).toBeInTheDocument();
    expect(article).not.toHaveBeenCalled();
  });

  it("서버 404면 404 화면", async () => {
    article.mockRejectedValue(new ApiError(404, "NOT_FOUND", "x"));
    render(<ArticlePage />);
    expect(await screen.findByText("페이지를 찾을 수 없어요")).toBeInTheDocument();
  });

  it("원문 링크에 rel noopener noreferrer", async () => {
    render(<ArticlePage />);
    const link = await screen.findByRole("link", { name: /원문 읽으러 가기/ });
    expect(link).toHaveAttribute("href", "https://velog.io/@a/b");
    expect(link).toHaveAttribute("target", "_blank");
    expect(link).toHaveAttribute("rel", "noopener noreferrer");
  });

  it("http/https가 아닌 주소는 링크로 만들지 않고 글자로만 보여 준다", async () => {
    article.mockResolvedValue(art({ url: "javascript:alert(1)" }));
    render(<ArticlePage />);
    expect(await screen.findByText("javascript:alert(1)")).toBeInTheDocument();
    expect(screen.queryByRole("link", { name: /원문 읽으러 가기/ })).toBeNull();
    expect(document.querySelector('a[href^="javascript"]')).toBeNull();
  });

  it("404 화면은 main을 중첩하지 않는다", async () => {
    search = "";
    render(<ArticlePage />);
    await screen.findByText("페이지를 찾을 수 없어요");
    expect(document.querySelector("main")).toBeNull();
  });

  it("?id가 바뀌면 다시 불러온다", async () => {
    const { rerender } = render(<ArticlePage />);
    await screen.findByText("긴 제목");
    search = "id=8";
    article.mockResolvedValue(art({ id: 8, title: "다른 제목" }));
    rerender(<ArticlePage />);
    expect(await screen.findByText("다른 제목")).toBeInTheDocument();
    expect(article).toHaveBeenLastCalledWith(8);
  });

  it("읽기 상태를 누르면 setStatus, 실패하면 되돌리고 토스트", async () => {
    const user = userEvent.setup();
    setStatus.mockRejectedValue(new ApiError(500, "UNKNOWN", "x"));
    render(<ArticlePage />);
    await user.click(await radio("완료"));
    expect(setStatus).toHaveBeenCalledWith(7, "DONE");
    await waitFor(() => expect(show).toHaveBeenCalled());
    expect(await radio("진행 중")).toHaveAttribute("aria-checked", "true");
  });

  it("빠르게 연타해도 직렬로 보내고 마지막 결과로 맞춘다", async () => {
    const user = userEvent.setup();
    const d1 = deferred();
    setStatus.mockReturnValueOnce(d1.promise).mockResolvedValue(undefined);
    render(<ArticlePage />);
    await user.click(await radio("완료"));
    await user.click(await radio("대기"));
    expect(setStatus).toHaveBeenCalledTimes(1);
    d1.resolve();
    await waitFor(() => expect(setStatus).toHaveBeenCalledTimes(2));
    expect(setStatus).toHaveBeenLastCalledWith(7, "WAITING");
    expect(await radio("대기")).toHaveAttribute("aria-checked", "true");
  });

  it("메모는 blur 때 한 번만 저장하고 값이 같으면 저장하지 않는다", async () => {
    const user = userEvent.setup();
    setMemo.mockResolvedValue(undefined);
    render(<ArticlePage />);
    const memo = await screen.findByRole("textbox", { name: "메모" });
    await user.click(memo);
    await user.tab();
    expect(setMemo).not.toHaveBeenCalled();
    await user.click(memo);
    await user.type(memo, "추가");
    await user.tab();
    await waitFor(() => expect(setMemo).toHaveBeenCalledTimes(1));
    expect(setMemo).toHaveBeenCalledWith(7, "처음 메모추가");
    await user.click(memo);
    await user.tab();
    expect(setMemo).toHaveBeenCalledTimes(1);
  });

  it("메모가 null이어도 빈 칸이고 blur만으로는 저장하지 않는다", async () => {
    const user = userEvent.setup();
    article.mockResolvedValue(art({ memo: null }));
    render(<ArticlePage />);
    const memo = await screen.findByRole("textbox", { name: "메모" });
    expect(memo).toHaveValue("");
    await user.click(memo);
    await user.tab();
    expect(setMemo).not.toHaveBeenCalled();
  });

  it("메모 저장이 실패하면 오류 문구", async () => {
    const user = userEvent.setup();
    setMemo.mockRejectedValue(new ApiError(500, "UNKNOWN", "x"));
    render(<ArticlePage />);
    const memo = await screen.findByRole("textbox", { name: "메모" });
    await user.type(memo, "a");
    await user.tab();
    expect(await screen.findByRole("alert")).toHaveTextContent("메모를 저장하지 못했어요");
  });

  it("단어 추가는 단어·뜻이 비면 요청하지 않는다", async () => {
    const user = userEvent.setup();
    render(<ArticlePage />);
    await screen.findByText("긴 제목");
    await user.type(screen.getByLabelText(/^단어/), "foo");
    await user.click(screen.getByRole("button", { name: "단어 추가" }));
    expect(addWord).not.toHaveBeenCalled();
    expect(screen.getByText("뜻을 입력해 주세요.")).toBeInTheDocument();
  });

  it("예문 501자는 막힌다", async () => {
    const user = userEvent.setup();
    render(<ArticlePage />);
    await screen.findByText("긴 제목");
    await user.type(screen.getByLabelText(/^단어/), "foo");
    await user.type(screen.getByLabelText(/^뜻/), "뜻");
    await user.click(screen.getByLabelText(/^예문/));
    await user.paste("a".repeat(501));
    await user.click(screen.getByRole("button", { name: "단어 추가" }));
    expect(addWord).not.toHaveBeenCalled();
    expect(screen.getByRole("alert")).toHaveTextContent("500자");
  });

  it("단어를 추가하면 목록에 나타나고 폼이 비워진다", async () => {
    const user = userEvent.setup();
    addWord.mockResolvedValue(word(1, "foo", { contextSentence: "A Foo here" }));
    render(<ArticlePage />);
    await screen.findByText("긴 제목");
    await user.type(screen.getByLabelText(/^단어/), "foo");
    await user.type(screen.getByLabelText(/^뜻/), "뜻");
    await user.click(screen.getByRole("button", { name: "단어 추가" }));
    expect(addWord).toHaveBeenCalledWith(7, { word: "foo", meaning: "뜻", contextSentence: undefined });
    const mark = await screen.findByText("Foo");
    expect(mark.tagName).toBe("MARK");
    expect(screen.getByLabelText(/^단어/)).toHaveValue("");
  });

  it("예문에 단어가 그대로 없으면 강조하지 않는다", async () => {
    articleWords.mockResolvedValue([word(1, "run", { contextSentence: "He was running." })]);
    render(<ArticlePage />);
    await screen.findByText("He was running.");
    expect(document.querySelector("mark")).toBeNull();
  });

  it("단어가 0개면 빈 상태 문구", async () => {
    render(<ArticlePage />);
    expect(await screen.findByText(/아직 모은 단어가 없어요/)).toBeInTheDocument();
  });

  it("단어 삭제는 확인 없이 지우고 토스트", async () => {
    const user = userEvent.setup();
    articleWords.mockResolvedValue([word(1, "foo")]);
    deleteWord.mockResolvedValue(undefined);
    render(<ArticlePage />);
    await user.click(await screen.findByRole("button", { name: "foo 삭제" }));
    expect(deleteWord).toHaveBeenCalledWith(1);
    await waitFor(() => expect(screen.queryByText("foo 뜻")).toBeNull());
    expect(show).toHaveBeenCalled();
  });

  it("암기 체크 실패는 되돌리고 토스트", async () => {
    const user = userEvent.setup();
    articleWords.mockResolvedValue([word(1, "foo")]);
    toggleWord.mockRejectedValue(new ApiError(500, "UNKNOWN", "x"));
    render(<ArticlePage />);
    const btn = await screen.findByRole("button", { name: "foo 암기 완료로 표시" });
    await user.click(btn);
    await waitFor(() => expect(show).toHaveBeenCalled());
    expect(btn).toHaveAttribute("aria-pressed", "false");
  });

  it("삭제 버튼은 다이얼로그를 열고 취소하면 요청이 없다", async () => {
    const user = userEvent.setup();
    render(<ArticlePage />);
    await user.click(await screen.findByRole("button", { name: "삭제" }));
    const dlg = await screen.findByRole("dialog");
    expect(within(dlg).getByText("이 콘텐츠를 삭제할까요?")).toBeInTheDocument();
    await user.click(within(dlg).getByRole("button", { name: "취소" }));
    expect(deleteArticle).not.toHaveBeenCalled();
  });

  it("삭제를 확인하면 deleteArticle 뒤 /queue/로 간다", async () => {
    const user = userEvent.setup();
    deleteArticle.mockResolvedValue(undefined);
    render(<ArticlePage />);
    await user.click(await screen.findByRole("button", { name: "삭제" }));
    const dlg = await screen.findByRole("dialog");
    await user.click(within(dlg).getByRole("button", { name: "삭제" }));
    await waitFor(() => expect(push).toHaveBeenCalledWith("/queue/"));
    expect(deleteArticle).toHaveBeenCalledWith(7);
  });
  describe("수정", () => {
    const open = async () => {
      const user = userEvent.setup();
      render(<ArticlePage />);
      await user.click(await screen.findByRole("button", { name: "수정" }));
      const dlg = await screen.findByRole("dialog", { name: "콘텐츠 수정" });
      return { user, dlg };
    };

    it("수정 창에 지금 값이 채워져 있다", async () => {
      const { dlg } = await open();
      expect(within(dlg).getByLabelText(/제목/)).toHaveValue("긴 제목");
      expect(within(dlg).getByLabelText(/주소/)).toHaveValue("https://velog.io/@a/b");
      expect(within(dlg).getByRole("radio", { name: "개발문서" })).toBeChecked();
    });

    it("취소하면 요청이 없다", async () => {
      const { user, dlg } = await open();
      await user.click(within(dlg).getByRole("button", { name: "취소" }));
      expect(updateArticle).not.toHaveBeenCalled();
    });

    it("제목이 비거나 http가 아닌 주소면 요청하지 않는다", async () => {
      const { user, dlg } = await open();
      await user.clear(within(dlg).getByLabelText(/제목/));
      await user.clear(within(dlg).getByLabelText(/주소/));
      await user.type(within(dlg).getByLabelText(/주소/), "ftp://a.com");
      await user.click(within(dlg).getByRole("button", { name: "저장" }));
      expect(within(dlg).getByText("제목을 입력해 주세요.")).toBeInTheDocument();
      expect(within(dlg).getByText("http:// 또는 https://로 시작하는 주소를 입력해 주세요.")).toBeInTheDocument();
      expect(updateArticle).not.toHaveBeenCalled();
    });

    it("저장하면 updateArticle을 부르고 화면의 제목·주소·카테고리가 바뀐다", async () => {
      updateArticle.mockResolvedValue(undefined);
      const { user, dlg } = await open();
      await user.clear(within(dlg).getByLabelText(/제목/));
      await user.type(within(dlg).getByLabelText(/제목/), "새 제목");
      await user.clear(within(dlg).getByLabelText(/주소/));
      await user.type(within(dlg).getByLabelText(/주소/), "https://new.dev/x");
      await user.click(within(dlg).getByRole("radio", { name: "AI" }));
      await user.click(within(dlg).getByRole("button", { name: "저장" }));
      await waitFor(() =>
        expect(updateArticle).toHaveBeenCalledWith(7, { title: "새 제목", url: "https://new.dev/x", category: "AI" }),
      );
      expect(await screen.findByRole("heading", { level: 1, name: "새 제목" })).toBeInTheDocument();
      expect(screen.getByRole("link", { name: /원문 읽으러 가기/ })).toHaveAttribute("href", "https://new.dev/x");
      await waitFor(() => expect(screen.queryByRole("dialog")).toBeNull());
      expect(screen.getByText("AI")).toBeInTheDocument();
      expect(show).toHaveBeenCalledWith("수정했어요.");
    });

    it("이미 저장한 다른 주소면(409) 주소 아래에 알리고 창을 닫지 않는다", async () => {
      updateArticle.mockRejectedValue(new ApiError(409, "DUPLICATE_ARTICLE", "x", 3));
      const { user, dlg } = await open();
      await user.clear(within(dlg).getByLabelText(/주소/));
      await user.type(within(dlg).getByLabelText(/주소/), "https://dup.dev/a");
      await user.click(within(dlg).getByRole("button", { name: "저장" }));
      expect(await within(dlg).findByText(/이미 저장한 다른 콘텐츠예요/)).toBeInTheDocument();
      expect(within(dlg).getByRole("link", { name: "저장한 콘텐츠 보기" })).toHaveAttribute("href", "/article?id=3");
      expect(screen.getByRole("heading", { level: 1, name: "긴 제목" })).toBeInTheDocument();
    });

    it("저장에 실패하면 토스트를 띄우고 창과 화면 값은 그대로다", async () => {
      updateArticle.mockRejectedValue(new Error("boom"));
      const { user, dlg } = await open();
      await user.click(within(dlg).getByRole("button", { name: "저장" }));
      await waitFor(() => expect(show).toHaveBeenCalledWith("저장하지 못했어요. 잠시 뒤 다시 시도해 주세요."));
      expect(screen.getByRole("dialog", { name: "콘텐츠 수정" })).toBeInTheDocument();
      expect(screen.getByRole("heading", { level: 1, name: "긴 제목" })).toBeInTheDocument();
    });
  });
});
