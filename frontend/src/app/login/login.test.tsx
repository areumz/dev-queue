import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api";
import LoginPage from "./page";

const replace = vi.fn();
const router = { replace }; // 실제 router처럼 렌더마다 같은 객체
let query = "";
let status = "anon";
const login = vi.fn();

vi.mock("next/navigation", () => ({
  useRouter: () => router,
  useSearchParams: () => new URLSearchParams(query),
}));
vi.mock("@/lib/session", () => ({ useSession: () => ({ login, status }) }));

async function submit() {
  await userEvent.type(screen.getByLabelText("아이디"), "areum");
  await userEvent.type(screen.getByLabelText("비밀번호"), "pw123456");
  await userEvent.click(screen.getByRole("button", { name: "로그인" }));
}

beforeEach(() => {
  replace.mockReset();
  login.mockReset();
  query = "";
  status = "anon";
});

describe("로그인 화면", () => {
  it("성공하면 login을 부르고 next=/queue/ 로 이동한다", async () => {
    query = "next=/queue/";
    login.mockImplementation(async () => {
      status = "authed";
    });
    render(<LoginPage />);
    await submit();
    expect(login).toHaveBeenCalledWith("areum", "pw123456");
    await waitFor(() => expect(replace).toHaveBeenCalledWith("/queue/"));
    expect(replace).toHaveBeenCalledTimes(1);
    expect(replace).not.toHaveBeenCalledWith("/home/");
  });

  it("next=//evil.com이면 /home/ 으로 간다", async () => {
    query = "next=//evil.com";
    login.mockImplementation(async () => {
      status = "authed";
    });
    render(<LoginPage />);
    await submit();
    await waitFor(() => expect(replace).toHaveBeenCalledWith("/home/"));
  });

  it("next=/login/ 이면 /home/ 으로 간다", async () => {
    query = "next=/login/";
    login.mockImplementation(async () => {
      status = "authed";
    });
    render(<LoginPage />);
    await submit();
    await waitFor(() => expect(replace).toHaveBeenCalledWith("/home/"));
  });

  it("이미 로그인했으면 next(없으면 /home/)로 보내고 폼은 그리지 않는다", async () => {
    status = "authed";
    query = "next=/queue/";
    const { unmount } = render(<LoginPage />);
    await waitFor(() => expect(replace).toHaveBeenCalledWith("/queue/"));
    expect(screen.queryByLabelText("아이디")).toBeNull();
    unmount();
    replace.mockReset();
    query = "";
    render(<LoginPage />);
    await waitFor(() => expect(replace).toHaveBeenCalledWith("/home/"));
  });

  it("세션을 확인하는 중에는 폼을 그리지 않는다", () => {
    status = "loading";
    render(<LoginPage />);
    expect(screen.queryByLabelText("아이디")).toBeNull();
    expect(replace).not.toHaveBeenCalled();
  });

  it("빠르게 두 번 제출해도 login은 한 번만 부른다", async () => {
    login.mockReturnValue(new Promise(() => {}));
    render(<LoginPage />);
    await userEvent.type(screen.getByLabelText("아이디"), "areum");
    await userEvent.type(screen.getByLabelText("비밀번호"), "pw123456{Enter}{Enter}");
    expect(login).toHaveBeenCalledTimes(1);
  });

  it("401이면 서버 문구를 role=alert로 보인다", async () => {
    login.mockRejectedValue(new ApiError(401, "INVALID_CREDENTIALS", "아이디 또는 비밀번호가 올바르지 않아요"));
    render(<LoginPage />);
    await submit();
    expect(await screen.findByRole("alert")).toHaveTextContent("아이디 또는 비밀번호가 올바르지 않아요");
    expect(replace).not.toHaveBeenCalled();
  });

  it("429이면 제출 버튼은 그대로 쓸 수 있고 문구를 보인다", async () => {
    login.mockRejectedValue(new ApiError(429, "LOGIN_LOCKED", "로그인 시도가 너무 많아요. 10분 뒤에 다시 시도해 주세요"));
    render(<LoginPage />);
    await submit();
    expect(await screen.findByRole("alert")).toHaveTextContent("10분 뒤에");
    const b = screen.getByRole("button", { name: "로그인" });
    expect(b).not.toBeDisabled();
    expect(b).not.toHaveAttribute("aria-busy");
  });

  it("제출 중에는 버튼이 busy다", async () => {
    login.mockReturnValue(new Promise(() => {}));
    render(<LoginPage />);
    await submit();
    expect(screen.getByRole("button", { name: "로그인 중" })).toHaveAttribute("aria-busy", "true");
  });

  it("expired=1이면 만료 안내가 보이고 오류 색이 아니다", () => {
    query = "expired=1";
    render(<LoginPage />);
    const n = screen.getByText("로그인이 만료됐어요. 다시 로그인해 주세요.");
    expect(n).toBeInTheDocument();
    expect(screen.queryByRole("alert")).toBeNull();
    expect(n.closest("[role=status]")?.className).not.toMatch(/danger/);
  });

  it("withdrawn, reset 안내가 보인다", () => {
    query = "withdrawn=1";
    const { unmount } = render(<LoginPage />);
    expect(screen.getByText(/탈퇴가 완료됐어요/)).toBeInTheDocument();
    unmount();
    query = "reset=1";
    render(<LoginPage />);
    expect(screen.getByText(/비밀번호를 바꿨어요/)).toBeInTheDocument();
  });

  it("google 코드가 있으면 실패 안내를 보인다", () => {
    query = "google=cannot-link";
    render(<LoginPage />);
    expect(screen.getByRole("alert")).toHaveTextContent("Google을 연결할 수 없어요");
  });

  it("Google 링크는 /oauth2/authorization/google 이다", () => {
    render(<LoginPage />);
    expect(screen.getByRole("link", { name: /Google로 로그인/ })).toHaveAttribute("href", "/oauth2/authorization/google");
    expect(screen.getByRole("link", { name: "비밀번호를 잊으셨나요?" })).toHaveAttribute("href", "/forgot-password/");
    expect(screen.getByRole("link", { name: "가입하기" })).toHaveAttribute("href", "/signup/");
  });
});
