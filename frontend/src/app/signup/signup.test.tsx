import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api";
import SignupPage from "./page";

vi.mock("next/navigation", () => ({ useRouter: () => ({ replace: vi.fn() }), useSearchParams: () => new URLSearchParams() }));
let status = "anon";
vi.mock("@/lib/session", () => ({ useSession: () => ({ status }) }));
const signup = vi.hoisted(() => vi.fn());
vi.mock("@/lib/endpoints", () => ({ signup }));

async function fillRequired() {
  await userEvent.type(screen.getByLabelText(/아이디/), "areum");
  await userEvent.type(screen.getByLabelText(/이메일/), "a@example.com");
  await userEvent.type(screen.getByLabelText(/비밀번호/), "Password1!");
}
const submit = () => userEvent.click(screen.getByRole("button", { name: "가입하기" }));
const ok = (status: "SENT" | "SKIPPED" | "RATE_LIMITED" | "FAILED") =>
  signup.mockResolvedValue({ id: 1, username: "areum", mail: { status } });

beforeEach(() => {
  signup.mockReset();
  status = "anon";
});

describe("가입 화면", () => {
  it("필수 칸이 비면 제출하지 않는다", async () => {
    render(<SignupPage />);
    await submit();
    expect(signup).not.toHaveBeenCalled();
    expect(screen.getAllByRole("alert").length).toBeGreaterThan(0);
  });

  it("SENT면 인증 메일을 보냈어요 안내와 로그인 링크가 보인다", async () => {
    ok("SENT");
    render(<SignupPage />);
    await fillRequired();
    await submit();
    expect(await screen.findByText(/인증 메일을 보냈어요/)).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "로그인하러 가기" })).toHaveAttribute("href", "/login/");
  });

  it("FAILED면 가입은 됐고 메일은 못 보냈다는 안내가 보인다", async () => {
    ok("FAILED");
    render(<SignupPage />);
    await fillRequired();
    await submit();
    expect(await screen.findByText(/인증 메일을 보내지 못했어요/)).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "가입했어요" })).toBeInTheDocument();
  });

  it("SKIPPED, RATE_LIMITED 안내", async () => {
    ok("RATE_LIMITED");
    const { unmount } = render(<SignupPage />);
    await fillRequired();
    await submit();
    expect(await screen.findByText(/너무 자주 요청했어요/)).toBeInTheDocument();
    unmount();
    ok("SKIPPED");
    render(<SignupPage />);
    await fillRequired();
    await submit();
    expect(await screen.findByText(/이미 인증됐어요/)).toBeInTheDocument();
  });

  it("409 DUPLICATE_USERNAME은 아이디 칸의 오류로 보인다", async () => {
    signup.mockRejectedValue(new ApiError(409, "DUPLICATE_USERNAME", "이미 사용 중인 아이디예요"));
    render(<SignupPage />);
    await fillRequired();
    await submit();
    expect(await screen.findByRole("alert")).toHaveTextContent("이미 사용 중인 아이디예요");
    expect(screen.getByLabelText(/아이디/)).toHaveAttribute("aria-invalid", "true");
  });

  it("409 DUPLICATE_EMAIL은 이메일 칸의 오류로 보인다", async () => {
    signup.mockRejectedValue(new ApiError(409, "DUPLICATE_EMAIL", "이미 가입된 이메일이에요"));
    render(<SignupPage />);
    await fillRequired();
    await submit();
    await screen.findByText("이미 가입된 이메일이에요");
    expect(screen.getByLabelText(/이메일/)).toHaveAttribute("aria-invalid", "true");
  });

  it("400이면 서버 문구를 폼 위에 보인다", async () => {
    signup.mockRejectedValue(new ApiError(400, "INVALID_REQUEST", "비밀번호는 8자 이상이어야 해요"));
    render(<SignupPage />);
    await fillRequired();
    await submit();
    expect(await screen.findByRole("alert")).toHaveTextContent("비밀번호는 8자 이상이어야 해요");
  });

  it("role을 선택하면 본문에 role 코드가 실린다", async () => {
    ok("SENT");
    render(<SignupPage />);
    await fillRequired();
    await userEvent.type(screen.getByLabelText(/닉네임/), "아름");
    await userEvent.selectOptions(screen.getByLabelText(/직군/), "BACKEND");
    await submit();
    await screen.findByText(/인증 메일을 보냈어요/);
    expect(signup).toHaveBeenCalledWith({
      username: "areum",
      email: "a@example.com",
      password: "Password1!",
      nickname: "아름",
      role: "BACKEND",
    });
  });

  it("닉네임을 비우면 본문에서 생략한다", async () => {
    ok("SENT");
    render(<SignupPage />);
    await fillRequired();
    await submit();
    await screen.findByText(/인증 메일을 보냈어요/);
    const body = signup.mock.calls[0][0];
    expect(body).not.toHaveProperty("nickname");
    expect(body).not.toHaveProperty("role");
  });

  it.each(["loading", "authed"])("세션이 %s이면 폼을 그리지 않는다", (st) => {
    status = st;
    render(<SignupPage />);
    expect(screen.queryByLabelText(/아이디/)).toBeNull();
  });

  it("빠르게 두 번 제출해도 signup은 한 번만 부른다", async () => {
    signup.mockReturnValue(new Promise(() => {}));
    render(<SignupPage />);
    await userEvent.type(screen.getByLabelText(/아이디/), "areum");
    await userEvent.type(screen.getByLabelText(/이메일/), "a@example.com");
    await userEvent.type(screen.getByLabelText(/비밀번호/), "Password1!{Enter}{Enter}");
    expect(signup).toHaveBeenCalledTimes(1);
  });

  it("비밀번호가 8자 미만이면 요청하지 않고 비밀번호 칸에 오류", async () => {
    render(<SignupPage />);
    await userEvent.type(screen.getByLabelText(/아이디/), "areum");
    await userEvent.type(screen.getByLabelText(/이메일/), "a@example.com");
    await userEvent.type(screen.getByLabelText(/비밀번호/), "short");
    await submit();
    expect(signup).not.toHaveBeenCalled();
    expect(screen.getByLabelText(/비밀번호/)).toHaveAttribute("aria-invalid", "true");
  });

  it("이메일 모양이 아니면 요청하지 않고 이메일 칸에 오류", async () => {
    render(<SignupPage />);
    await userEvent.type(screen.getByLabelText(/아이디/), "areum");
    await userEvent.type(screen.getByLabelText(/이메일/), "not-an-email");
    await userEvent.type(screen.getByLabelText(/비밀번호/), "Password1!");
    await submit();
    expect(signup).not.toHaveBeenCalled();
    expect(screen.getByLabelText(/이메일/)).toHaveAttribute("aria-invalid", "true");
  });
});
