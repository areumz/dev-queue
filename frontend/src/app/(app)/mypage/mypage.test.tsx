import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import type { Me } from "../../../lib/types";

const replace = vi.fn();
let search = "";
vi.mock("next/navigation", () => ({
  useRouter: () => ({ replace, push: replace }),
  useSearchParams: () => new URLSearchParams(search),
}));
const refresh = vi.fn();
const endSession = vi.fn();
let me: Me;
vi.mock("../../../lib/session", () => ({ useSession: () => ({ me, refresh, endSession, status: "authed" }) }));
vi.mock("../../../lib/api", async (orig) => {
  const m = await orig<typeof import("../../../lib/api")>();
  return { ...m, resetCsrf: vi.fn(m.resetCsrf) };
});

import { resetCsrf } from "../../../lib/api";
import MyPage from "./page";

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
const BASE: Me = {
  id: 1, username: "u", nickname: "아름", role: "BACKEND", roleDetail: null, email: "a@b.com",
  emailVerified: false, hasPassword: true, googleLinked: false,
};
let routes: Record<string, () => Response>;
let fetchMock: ReturnType<typeof vi.fn>;
const body = (path: string) => {
  const c = fetchMock.mock.calls.find((x) => x[0] === path);
  return c ? JSON.parse(c[1].body) : undefined;
};

beforeEach(() => {
  replace.mockClear();
  refresh.mockReset().mockResolvedValue(undefined);
  endSession.mockClear();
  vi.mocked(resetCsrf).mockClear();
  search = "";
  me = { ...BASE };
  routes = {};
  fetchMock = vi.fn(async (path: string) => {
    if (path === "/api/csrf") return json({ headerName: "X-CSRF-TOKEN", token: "t" });
    return (routes[path] ?? (() => new Response(null, { status: 204 })))();
  });
  vi.stubGlobal("fetch", fetchMock);
});

const err = (status: number, code: string, message = "m") => () => json({ code, message }, status);

describe("마이페이지", () => {
  it("hasPassword false면 비밀번호 변경 영역이 없다", () => {
    me = { ...BASE, hasPassword: false };
    render(<MyPage />);
    expect(screen.queryByRole("heading", { name: "비밀번호 변경" })).not.toBeInTheDocument();
    expect(screen.queryByLabelText("현재 비밀번호")).not.toBeInTheDocument();
  });

  it("비밀번호 변경 400 WRONG_PASSWORD는 현재 비밀번호 칸의 오류이고 로그인 화면으로 가지 않는다", async () => {
    routes["/api/me/password"] = err(400, "WRONG_PASSWORD", "현재 비밀번호가 맞지 않아요");
    const user = userEvent.setup();
    render(<MyPage />);
    await user.type(screen.getByLabelText("현재 비밀번호"), "oldpass123");
    await user.type(screen.getByLabelText("새 비밀번호"), "newpass123");
    await user.click(screen.getByRole("button", { name: "비밀번호 바꾸기" }));
    const cur = screen.getByLabelText("현재 비밀번호");
    await waitFor(() => expect(cur).toHaveAttribute("aria-invalid", "true"));
    expect(screen.getByText("현재 비밀번호가 맞지 않아요")).toBeInTheDocument();
    expect(replace).not.toHaveBeenCalled();
    expect(body("/api/me/password")).toEqual({ currentPassword: "oldpass123", newPassword: "newpass123" });
  });

  it("새 비밀번호가 8자 미만이거나 72바이트를 넘으면 요청하지 않는다", async () => {
    const user = userEvent.setup();
    render(<MyPage />);
    await user.type(screen.getByLabelText("현재 비밀번호"), "oldpass123");
    await user.type(screen.getByLabelText("새 비밀번호"), "short");
    await user.click(screen.getByRole("button", { name: "비밀번호 바꾸기" }));
    expect(screen.getByText(/8자 이상, 72바이트 이하/)).toBeInTheDocument();
    await user.clear(screen.getByLabelText("새 비밀번호"));
    await user.type(screen.getByLabelText("새 비밀번호"), "가".repeat(25));
    await user.click(screen.getByRole("button", { name: "비밀번호 바꾸기" }));
    expect(fetchMock.mock.calls.some((c) => c[0] === "/api/me/password")).toBe(false);
  });

  it("비밀번호 계정 탈퇴는 password를, 비밀번호 없는 계정은 confirmPhrase를 본문에 싣는다", async () => {
    const user = userEvent.setup();
    const { unmount } = render(<MyPage />);
    await user.click(screen.getByRole("button", { name: "탈퇴하기" }));
    const dlg = await screen.findByRole("dialog");
    await user.type(within(dlg).getByLabelText("비밀번호"), "pw-12345");
    await user.click(within(dlg).getByRole("button", { name: "탈퇴하기" }));
    await waitFor(() => expect(body("/api/me/withdraw")).toEqual({ password: "pw-12345" }));
    unmount();

    fetchMock.mockClear();
    me = { ...BASE, hasPassword: false };
    render(<MyPage />);
    await user.click(screen.getByRole("button", { name: "탈퇴하기" }));
    const d2 = await screen.findByRole("dialog");
    expect(within(d2).getByText(/탈퇴합니다/)).toBeInTheDocument();
    await user.type(within(d2).getByLabelText("확인 문구"), "탈퇴합니다");
    await user.click(within(d2).getByRole("button", { name: "탈퇴하기" }));
    await waitFor(() => expect(body("/api/me/withdraw")).toEqual({ confirmPhrase: "탈퇴합니다" }));
  });

  it("탈퇴 성공 뒤 resetCsrf가 불리고 /login/?withdrawn=1로 가며 세션을 끝낸다", async () => {
    const user = userEvent.setup();
    render(<MyPage />);
    await user.click(screen.getByRole("button", { name: "탈퇴하기" }));
    const dlg = await screen.findByRole("dialog");
    await user.type(within(dlg).getByLabelText("비밀번호"), "pw-12345");
    await user.click(within(dlg).getByRole("button", { name: "탈퇴하기" }));
    await waitFor(() => expect(replace).toHaveBeenCalledWith("/login/?withdrawn=1"));
    expect(resetCsrf).toHaveBeenCalled();
    expect(endSession).toHaveBeenCalled();
  });

  it("탈퇴 400은 다이얼로그 칸의 오류이고 다이얼로그가 열려 있다", async () => {
    routes["/api/me/withdraw"] = err(400, "WRONG_PASSWORD", "비밀번호가 맞지 않아요");
    const user = userEvent.setup();
    render(<MyPage />);
    await user.click(screen.getByRole("button", { name: "탈퇴하기" }));
    const dlg = await screen.findByRole("dialog");
    await user.type(within(dlg).getByLabelText("비밀번호"), "x");
    await user.click(within(dlg).getByRole("button", { name: "탈퇴하기" }));
    expect(await within(dlg).findByText("비밀번호가 맞지 않아요")).toBeInTheDocument();
    expect(screen.getByRole("dialog")).toBeInTheDocument();
    expect(replace).not.toHaveBeenCalled();
  });

  it("탈퇴 다이얼로그를 취소하면 아무것도 보내지 않는다", async () => {
    const user = userEvent.setup();
    render(<MyPage />);
    await user.click(screen.getByRole("button", { name: "탈퇴하기" }));
    const dlg = await screen.findByRole("dialog");
    await user.click(within(dlg).getByRole("button", { name: "취소" }));
    expect(fetchMock.mock.calls.some((c) => c[0] === "/api/me/withdraw")).toBe(false);
  });

  it("이메일 재발송 RATE_LIMITED 안내", async () => {
    routes["/api/me/email/resend"] = () => json({ mail: { status: "RATE_LIMITED" } });
    const user = userEvent.setup();
    render(<MyPage />);
    await user.click(screen.getByRole("button", { name: "인증 메일 다시 보내기" }));
    expect(await screen.findByText(/너무 자주 요청했어요/)).toBeInTheDocument();
  });

  it("이메일 재발송은 응답 전에 또 눌러도 한 번만 보낸다", async () => {
    let release!: () => void;
    const gate = new Promise<void>((r) => (release = r));
    fetchMock.mockImplementation(async (path: string) => {
      if (path === "/api/csrf") return json({ headerName: "X-CSRF-TOKEN", token: "t" });
      await gate;
      return json({ mail: { status: "SENT" } });
    });
    const user = userEvent.setup();
    render(<MyPage />);
    const b = screen.getByRole("button", { name: "인증 메일 다시 보내기" });
    await user.click(b);
    await user.click(b);
    release();
    await screen.findByText(/인증 메일을 보냈어요/);
    expect(fetchMock.mock.calls.filter((c) => c[0] === "/api/me/email/resend")).toHaveLength(1);
  });

  it("프로필을 저장하면 세션 me를 새로 받고 이메일을 바꾸면 인증 메일 안내를 보인다", async () => {
    routes["/api/me"] = () => json({ emailChanged: true, mail: { status: "SENT" } });
    const user = userEvent.setup();
    render(<MyPage />);
    await user.clear(screen.getByLabelText("닉네임"));
    await user.type(screen.getByLabelText("닉네임"), "새이름");
    await user.clear(screen.getByLabelText("이메일"));
    await user.type(screen.getByLabelText("이메일"), "new@b.com");
    await user.click(screen.getByRole("button", { name: "저장" }));
    expect(await screen.findByText(/인증 메일을 보냈어요/)).toBeInTheDocument();
    expect(refresh).toHaveBeenCalled();
    expect(body("/api/me")).toEqual({ nickname: "새이름", role: "BACKEND", email: "new@b.com" });
  });

  it("DUPLICATE_EMAIL은 이메일 칸의 오류", async () => {
    routes["/api/me"] = err(409, "DUPLICATE_EMAIL", "이미 쓰는 이메일이에요");
    const user = userEvent.setup();
    render(<MyPage />);
    await user.type(screen.getByLabelText("이메일"), "x");
    await user.click(screen.getByRole("button", { name: "저장" }));
    expect(await screen.findByText("이미 쓰는 이메일이에요")).toBeInTheDocument();
    expect(screen.getByLabelText("이메일")).toHaveAttribute("aria-invalid", "true");
  });

  it("?google=코드는 연결 결과를 안내한다", () => {
    search = "google=already-linked";
    render(<MyPage />);
    expect(screen.getByText("이미 다른 계정에 연결된 Google 계정이에요.")).toBeInTheDocument();
  });

  it("?google=linked는 성공 안내, googleLinked면 연결됨 표시와 버튼 없음", () => {
    search = "google=linked";
    me = { ...BASE, googleLinked: true };
    render(<MyPage />);
    expect(screen.getAllByText(/Google 계정을 연결했어요|연결돼 있어요/).length).toBeGreaterThan(0);
    expect(screen.queryByRole("button", { name: "Google 계정 연결" })).not.toBeInTheDocument();
  });

  it("Google 연결: POST 뒤 /oauth2/authorization/google로 이동", async () => {
    const assign = vi.fn();
    vi.stubGlobal("location", { ...window.location, assign });
    const user = userEvent.setup();
    render(<MyPage />);
    await user.click(screen.getByRole("button", { name: "Google 계정 연결" }));
    await waitFor(() => expect(assign).toHaveBeenCalledWith("/oauth2/authorization/google"));
    expect(fetchMock.mock.calls.some((c) => c[0] === "/api/me/google/link")).toBe(true);
  });

  it("탈퇴 요청 중에는 취소·Esc로 닫히지 않는다", async () => {
    let release!: () => void;
    const gate = new Promise<void>((r) => (release = r));
    fetchMock.mockImplementation(async (path: string) => {
      if (path === "/api/csrf") return json({ headerName: "X-CSRF-TOKEN", token: "t" });
      await gate;
      return new Response(null, { status: 204 });
    });
    const user = userEvent.setup();
    render(<MyPage />);
    await user.click(screen.getByRole("button", { name: "탈퇴하기" }));
    const dlg = await screen.findByRole("dialog");
    await user.type(within(dlg).getByLabelText("비밀번호"), "pw");
    await user.click(within(dlg).getByRole("button", { name: "탈퇴하기" }));
    expect(within(dlg).getByRole("button", { name: "취소" })).toBeDisabled();
    await user.keyboard("{Escape}");
    expect(screen.getByRole("dialog")).toBeInTheDocument();
    release();
    await waitFor(() => expect(replace).toHaveBeenCalled());
  });

  it("이메일 형식이 아니면 이메일 칸 오류이고 요청하지 않는다", async () => {
    const user = userEvent.setup();
    render(<MyPage />);
    await user.clear(screen.getByLabelText("이메일"));
    await user.type(screen.getByLabelText("이메일"), "not-an-email");
    await user.click(screen.getByRole("button", { name: "저장" }));
    expect(screen.getByText("이메일 형식을 확인해 주세요.")).toBeInTheDocument();
    expect(fetchMock.mock.calls.some((c) => c[0] === "/api/me")).toBe(false);
  });

  it("직군이 있으면 선택 안 함을 보이지 않는다", () => {
    render(<MyPage />);
    expect(screen.queryByRole("option", { name: "선택 안 함" })).not.toBeInTheDocument();
  });
});
