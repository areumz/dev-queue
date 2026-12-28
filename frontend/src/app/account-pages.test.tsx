import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api";
import VerifyEmailPage from "./verify-email/page";
import ForgotPasswordPage from "./forgot-password/page";
import ResetPasswordPage from "./reset-password/page";

let query = "";
vi.mock("next/navigation", () => ({ useSearchParams: () => new URLSearchParams(query) }));

const ep = vi.hoisted(() => ({
  verifyEmailInfo: vi.fn(),
  verifyEmail: vi.fn(),
  forgotPassword: vi.fn(),
  checkResetToken: vi.fn(),
  resetPassword: vi.fn(),
}));
vi.mock("@/lib/endpoints", () => ep);

beforeEach(() => {
  query = "";
  Object.values(ep).forEach((f) => f.mockReset());
});

describe("verify-email", () => {
  it("verify: 토큰 확인 GET만 하고 POST는 인증하기를 눌러야 보낸다", async () => {
    query = "token=abc";
    ep.verifyEmailInfo.mockResolvedValue({ account: "areum" });
    ep.verifyEmail.mockResolvedValue(undefined);
    render(<VerifyEmailPage />);
    expect(await screen.findByText("이메일을 인증할까요?")).toBeInTheDocument();
    expect(screen.getByText("areum")).toBeInTheDocument();
    expect(ep.verifyEmailInfo).toHaveBeenCalledWith("abc");
    expect(ep.verifyEmail).not.toHaveBeenCalled();
    await userEvent.click(screen.getByRole("button", { name: "이메일 인증하기" }));
    expect(ep.verifyEmail).toHaveBeenCalledWith("abc");
    expect(await screen.findByText("이메일 인증이 끝났어요")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "로그인" })).toHaveAttribute("href", "/login/");
  });

  it("verify: 400이면 무효 문구", async () => {
    query = "token=abc";
    ep.verifyEmailInfo.mockResolvedValue({ account: "areum" });
    ep.verifyEmail.mockRejectedValue(new ApiError(400, "INVALID_TOKEN", "x"));
    render(<VerifyEmailPage />);
    await userEvent.click(await screen.findByRole("button", { name: "이메일 인증하기" }));
    expect(await screen.findByText("유효하지 않거나 만료된 링크예요")).toBeInTheDocument();
    expect(screen.getByText(/마이페이지에서 인증 메일을 다시 보낼 수 있어요/)).toBeInTheDocument();
  });

  it("verify: 토큰 확인이 400이어도 무효 문구", async () => {
    query = "token=abc";
    ep.verifyEmailInfo.mockRejectedValue(new ApiError(400, "INVALID_TOKEN", "x"));
    render(<VerifyEmailPage />);
    expect(await screen.findByText("유효하지 않거나 만료된 링크예요")).toBeInTheDocument();
  });

  it("verify: 409면 이미 쓰는 이메일 문구", async () => {
    query = "token=abc";
    ep.verifyEmailInfo.mockResolvedValue({ account: "areum" });
    ep.verifyEmail.mockRejectedValue(new ApiError(409, "DUPLICATE_EMAIL", "x"));
    render(<VerifyEmailPage />);
    await userEvent.click(await screen.findByRole("button", { name: "이메일 인증하기" }));
    expect(await screen.findByText("이미 사용 중인 이메일이에요")).toBeInTheDocument();
  });

  it("verify: 토큰 쿼리가 없으면 요청 없이 무효 화면", () => {
    render(<VerifyEmailPage />);
    expect(screen.getByText("유효하지 않거나 만료된 링크예요")).toBeInTheDocument();
    expect(ep.verifyEmailInfo).not.toHaveBeenCalled();
  });

  it("verify: 인증하기를 연타해도 POST는 한 번", async () => {
    query = "token=abc";
    ep.verifyEmailInfo.mockResolvedValue({ account: "areum" });
    ep.verifyEmail.mockReturnValue(new Promise(() => {}));
    render(<VerifyEmailPage />);
    const b = await screen.findByRole("button", { name: "이메일 인증하기" });
    await userEvent.dblClick(b);
    expect(ep.verifyEmail).toHaveBeenCalledTimes(1);
  });
});

describe("forgot-password", () => {
  it("forgot: 이메일이 없는 주소여도 같은 문구", async () => {
    ep.forgotPassword.mockResolvedValue(undefined);
    render(<ForgotPasswordPage />);
    await userEvent.type(screen.getByLabelText("이메일"), "nobody@x.com");
    await userEvent.click(screen.getByRole("button", { name: "재설정 링크 받기" }));
    expect(ep.forgotPassword).toHaveBeenCalledWith("nobody@x.com");
    expect(await screen.findByText(/입력한 이메일로 가입한 계정이 있으면 재설정 링크를 보냈어요/)).toBeInTheDocument();
  });

  it("forgot: 빈 이메일이면 요청하지 않고 안내한다", async () => {
    render(<ForgotPasswordPage />);
    await userEvent.click(screen.getByRole("button", { name: "재설정 링크 받기" }));
    expect(ep.forgotPassword).not.toHaveBeenCalled();
    expect(screen.getByRole("alert")).toHaveTextContent("이메일 형식을 확인해 주세요.");
  });

  it("forgot: 연타해도 요청은 한 번", async () => {
    ep.forgotPassword.mockReturnValue(new Promise(() => {}));
    render(<ForgotPasswordPage />);
    await userEvent.type(screen.getByLabelText("이메일"), "a@x.com");
    await userEvent.dblClick(screen.getByRole("button", { name: "재설정 링크 받기" }));
    expect(ep.forgotPassword).toHaveBeenCalledTimes(1);
  });
});

describe("reset-password", () => {
  it("reset: 8자 미만이면 요청하지 않고 칸에 오류", async () => {
    query = "token=t1";
    ep.checkResetToken.mockResolvedValue(undefined);
    render(<ResetPasswordPage />);
    await userEvent.type(await screen.findByLabelText("새 비밀번호"), "short");
    await userEvent.click(screen.getByRole("button", { name: "비밀번호 바꾸기" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("8자 이상");
    expect(ep.resetPassword).not.toHaveBeenCalled();
  });

  it("reset: 서버가 400을 주면 서버 문구를 그대로 보인다", async () => {
    query = "token=t1";
    ep.checkResetToken.mockResolvedValue(undefined);
    ep.resetPassword.mockRejectedValue(new ApiError(400, "INVALID_REQUEST", "서버 문구"));
    render(<ResetPasswordPage />);
    await userEvent.type(await screen.findByLabelText("새 비밀번호"), "Password1!");
    await userEvent.click(screen.getByRole("button", { name: "비밀번호 바꾸기" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("서버 문구");
    expect(ep.resetPassword).toHaveBeenCalledWith("t1", "Password1!");
  });

  it("reset: 성공하면 완료와 로그인 링크", async () => {
    query = "token=t1";
    ep.checkResetToken.mockResolvedValue(undefined);
    ep.resetPassword.mockResolvedValue(undefined);
    render(<ResetPasswordPage />);
    await userEvent.type(await screen.findByLabelText("새 비밀번호"), "longenough1");
    await userEvent.click(screen.getByRole("button", { name: "비밀번호 바꾸기" }));
    expect(await screen.findByText("비밀번호를 바꿨어요")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "로그인" })).toHaveAttribute("href", "/login/");
  });

  it("reset: 무효 토큰이면 forgot 링크가 보인다", async () => {
    query = "token=bad";
    ep.checkResetToken.mockRejectedValue(new ApiError(400, "INVALID_TOKEN", "x"));
    render(<ResetPasswordPage />);
    const a = await screen.findByRole("link", { name: "재설정 링크 다시 받기" });
    expect(a).toHaveAttribute("href", "/forgot-password/");
  });

  it("reset: 토큰이 없으면 요청 없이 무효 화면", () => {
    render(<ResetPasswordPage />);
    expect(screen.getByRole("link", { name: "재설정 링크 다시 받기" })).toBeInTheDocument();
    expect(ep.checkResetToken).not.toHaveBeenCalled();
  });

  it("reset: 연타해도 요청은 한 번", async () => {
    query = "token=t1";
    ep.checkResetToken.mockResolvedValue(undefined);
    ep.resetPassword.mockReturnValue(new Promise(() => {}));
    render(<ResetPasswordPage />);
    await userEvent.type(await screen.findByLabelText("새 비밀번호"), "longenough1");
    await userEvent.dblClick(screen.getByRole("button", { name: "비밀번호 바꾸기" }));
    await waitFor(() => expect(ep.resetPassword).toHaveBeenCalledTimes(1));
  });
});
