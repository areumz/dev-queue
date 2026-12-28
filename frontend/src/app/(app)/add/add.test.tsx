import { act, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "../../../lib/api";

const show = vi.fn();
const push = vi.fn();
vi.mock("../../../components/Toast", () => ({ useToast: () => ({ show }) }));
vi.mock("next/navigation", () => ({ useRouter: () => ({ push }) }));
const createArticle = vi.fn();
const deleteArticle = vi.fn();
vi.mock("../../../lib/endpoints", () => ({
  createArticle: (...a: unknown[]) => createArticle(...a),
  deleteArticle: (...a: unknown[]) => deleteArticle(...a),
}));

import AddPage from "./page";

afterEach(() => window.removeEventListener("devqueue:article-deleted", onDeleted));

let heard: unknown[] = [];
const onDeleted = (e: Event) => heard.push((e as CustomEvent).detail);
beforeEach(() => {
  heard = [];
  window.addEventListener("devqueue:article-deleted", onDeleted);
  show.mockClear();
  push.mockClear();
  createArticle.mockReset();
  deleteArticle.mockReset();
});

async function fill(user: ReturnType<typeof userEvent.setup>, url = "https://a.com/p", title = "제목", cat: string | null = "AI") {
  if (url) await user.type(screen.getByLabelText(/주소/), url);
  if (title) await user.type(screen.getByLabelText(/제목/), title);
  if (cat) await user.click(screen.getByRole("radio", { name: cat }));
}
const save = () => screen.getByRole("button", { name: /^저장/ });

describe("링크 추가", () => {
  it("http/https가 아니면 요청하지 않고 주소 칸에 오류", async () => {
    const user = userEvent.setup();
    render(<AddPage />);
    await fill(user, "ftp://a.com");
    await user.click(save());
    expect(createArticle).not.toHaveBeenCalled();
    expect(screen.getByRole("alert")).toHaveTextContent("http:// 또는 https://로 시작하는 주소를 입력해 주세요.");
  });

  it("제목·주소·카테고리가 비면 요청하지 않는다", async () => {
    const user = userEvent.setup();
    render(<AddPage />);
    await user.click(save());
    expect(createArticle).not.toHaveBeenCalled();
    expect(screen.getAllByRole("alert").length).toBe(3);
    expect(screen.getByText("제목을 입력해 주세요.")).toBeInTheDocument();
  });

  it("메모는 255자까지만 입력된다", async () => {
    render(<AddPage />);
    expect(screen.getByLabelText(/메모/)).toHaveAttribute("maxLength", "255");
  });

  it("409는 저장한 콘텐츠 링크를 보인다", async () => {
    createArticle.mockRejectedValue(new ApiError(409, "DUPLICATE_ARTICLE", "dup", 7));
    const user = userEvent.setup();
    render(<AddPage />);
    await fill(user);
    await user.click(save());
    expect(await screen.findByText(/이미 저장한 콘텐츠예요/)).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "저장한 콘텐츠 보기" })).toHaveAttribute("href", expect.stringMatching(/^\/article\/?\?id=7$/));
  });

  it("400은 서버 문구를 주소 칸에 보인다", async () => {
    createArticle.mockRejectedValue(new ApiError(400, "INVALID_URL", "서버가 거절한 주소"));
    const user = userEvent.setup();
    render(<AddPage />);
    await fill(user);
    await user.click(save());
    expect(await screen.findByText("서버가 거절한 주소")).toBeInTheDocument();
  });

  it("성공하면 /queue/로 가고 실행 취소가 deleteArticle(id)를 부른다", async () => {
    createArticle.mockResolvedValue({ id: 42 });
    deleteArticle.mockResolvedValue(undefined);
    const user = userEvent.setup();
    render(<AddPage />);
    await fill(user);
    await user.type(screen.getByLabelText(/메모/), "나중에");
    await user.click(save());
    await waitFor(() => expect(push).toHaveBeenCalledWith("/queue/"));
    expect(createArticle).toHaveBeenCalledWith({ title: "제목", url: "https://a.com/p", category: "AI", memo: "나중에" });
    expect(show).toHaveBeenCalledWith("저장했어요", expect.objectContaining({ label: "실행 취소" }));
    await act(async () => show.mock.calls[0][1].onClick());
    expect(deleteArticle).toHaveBeenCalledWith(42);
    expect(heard).toEqual([42]);
  });

  it("제출 중에는 loading이고 중복 요청이 없다", async () => {
    let resolve!: (v: unknown) => void;
    createArticle.mockReturnValue(new Promise((r) => (resolve = r)));
    const user = userEvent.setup();
    render(<AddPage />);
    await fill(user);
    await user.click(save());
    await user.click(save());
    await user.type(screen.getByLabelText(/제목/), "{Enter}");
    expect(createArticle).toHaveBeenCalledTimes(1);
    expect(save()).toHaveAttribute("aria-busy", "true");
    await act(async () => resolve({ id: 1 }));
  });
});
