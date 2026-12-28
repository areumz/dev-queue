import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

const push = vi.fn();
let path = "/queue/";
vi.mock("next/navigation", () => ({ usePathname: () => path, useRouter: () => ({ push }) }));
const logout = vi.fn(async () => {});
let nickname: string | null = "아름";
vi.mock("../lib/session", () => ({
  useSession: () => ({ me: { id: 1, username: "kim", nickname }, status: "authed", logout }),
}));

import NotFound from "../app/not-found";
import { AppShell } from "./AppShell";

beforeEach(() => {
  push.mockClear();
  logout.mockClear();
  path = "/queue/";
  nickname = "아름";
});

describe("AppShell", () => {
  it("현재 경로의 메뉴만 aria-current=page", () => {
    render(<AppShell>x</AppShell>);
    expect(screen.getByRole("link", { name: "내 큐" })).toHaveAttribute("aria-current", "page");
    expect(screen.getByRole("link", { name: "홈" })).not.toHaveAttribute("aria-current");
    expect(screen.getByRole("link", { name: "단어장" })).not.toHaveAttribute("aria-current");
  });

  it("슬래시 없는 경로도 맞춘다", () => {
    path = "/vocab";
    render(<AppShell>x</AppShell>);
    expect(screen.getByRole("link", { name: "단어장" })).toHaveAttribute("aria-current", "page");
  });

  it("로그아웃을 누르면 logout을 부르고 /login/으로 간다", async () => {
    const user = userEvent.setup();
    render(<AppShell>x</AppShell>);
    const trigger = screen.getByRole("button", { name: "내 계정" });
    expect(trigger).toHaveTextContent("아");
    expect(trigger).toHaveAttribute("aria-expanded", "false");
    await user.click(trigger);
    expect(screen.getByRole("link", { name: "마이페이지" })).toHaveAttribute("href", expect.stringMatching(/^\/mypage\/?$/));
    await user.click(screen.getByRole("button", { name: "로그아웃" }));
    expect(logout).toHaveBeenCalled();
    expect(push).toHaveBeenCalledWith("/login/");
  });

  it("logout이 실패해도 /login/으로 가고 처리 안 된 거부가 없다", async () => {
    const unhandled = vi.fn();
    process.on("unhandledRejection", unhandled);
    logout.mockRejectedValueOnce(new Error("boom"));
    const user = userEvent.setup();
    render(<AppShell>x</AppShell>);
    await user.click(screen.getByRole("button", { name: "내 계정" }));
    await user.click(screen.getByRole("button", { name: "로그아웃" }));
    expect(push).toHaveBeenCalledWith("/login/");
    expect(screen.queryByRole("link", { name: "마이페이지" })).toBeNull();
    await new Promise((r) => setTimeout(r, 0));
    process.off("unhandledRejection", unhandled);
    expect(unhandled).not.toHaveBeenCalled();
  });

  it("닉네임이 비면 아이디 첫 글자, null이어도 마찬가지", () => {
    nickname = "";
    const { unmount } = render(<AppShell>x</AppShell>);
    expect(screen.getByRole("button", { name: "내 계정" })).toHaveTextContent("k");
    unmount();
    nickname = null;
    render(<AppShell>x</AppShell>);
    expect(screen.getByRole("button", { name: "내 계정" })).toHaveTextContent("k");
  });

  it("Esc로 계정 메뉴를 닫고 포커스가 돌아온다", async () => {
    const user = userEvent.setup();
    render(<AppShell>x</AppShell>);
    const trigger = screen.getByRole("button", { name: "내 계정" });
    await user.click(trigger);
    await user.keyboard("{Escape}");
    expect(screen.queryByRole("link", { name: "마이페이지" })).toBeNull();
    expect(trigger).toHaveFocus();
  });

  it("링크 추가는 /add/ 링크다", () => {
    render(<AppShell>x</AppShell>);
    expect(screen.getByRole("link", { name: "링크 추가" })).toHaveAttribute("href", expect.stringMatching(/^\/add\/?$/));
    expect(screen.getByRole("link", { name: /devqueue/ })).toHaveAttribute("href", expect.stringMatching(/^\/home\/?$/));
  });
});

describe("not-found", () => {
  it('404 화면에 "페이지를 찾을 수 없어요"와 홈 링크가 있다', () => {
    render(<NotFound />);
    expect(screen.getByText("페이지를 찾을 수 없어요")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "홈으로 가기" })).toHaveAttribute("href", expect.stringMatching(/^\/home\/?$/));
  });
});
