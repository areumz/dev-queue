import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { act, useEffect } from "react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

const replace = vi.fn();
let path = "/article/";
vi.mock("next/navigation", () => ({
  useRouter: () => ({ replace }),
  usePathname: () => path,
}));
vi.mock("./api", async (orig) => {
  const m = await orig<typeof import("./api")>();
  return { ...m, resetCsrf: vi.fn(m.resetCsrf) };
});

import { ApiError, api, resetCsrf } from "./api";
import { RequireAuth, SessionProvider, useSession } from "./session";

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
const ME = { id: 1, username: "u", nickname: "n" };
let fetchMock: ReturnType<typeof vi.fn>;
let meStatus: number;
let meNetworkDown = false;

beforeEach(() => {
  replace.mockClear();
  path = "/article/";
  vi.mocked(resetCsrf).mockClear();
  meStatus = 200;
  meNetworkDown = false;
  fetchMock = vi.fn(async (path: string) => {
    if (path === "/api/csrf") return json({ headerName: "X-CSRF-TOKEN", token: "t" });
    if (path === "/api/me" && meNetworkDown) throw new TypeError("Failed to fetch");
    if (path === "/api/me") return meStatus === 200 ? json(ME) : json({ code: "UNAUTHORIZED", message: "x" }, meStatus);
    return json({ id: 1, username: "u", nickname: "n" });
  });
  vi.stubGlobal("fetch", fetchMock);
});
afterEach(() => vi.unstubAllGlobals());

const box: { ctx?: ReturnType<typeof useSession> } = {};
function Probe() {
  const s = useSession();
  useEffect(() => {
    box.ctx = s;
  });
  return <p>{s.status}</p>;
}
const mount = () =>
  render(
    <SessionProvider>
      <Probe />
    </SessionProvider>,
  );
const meCalls = () => fetchMock.mock.calls.filter((c) => c[0] === "/api/me").length;

describe("session", () => {
  it("me 200이면 authed", async () => {
    mount();
    expect(await screen.findByText("authed")).toBeInTheDocument();
    expect(box.ctx!.me?.username).toBe("u");
  });

  it("me 401이면 anon", async () => {
    meStatus = 401;
    mount();
    expect(await screen.findByText("anon")).toBeInTheDocument();
    expect(box.ctx!.me).toBeNull();
  });

  it("me가 500이면 anon이 아니라 error로 둔다", async () => {
    meStatus = 500;
    mount();
    expect(await screen.findByText("error")).toBeInTheDocument();
  });

  it("네트워크 오류도 error이고 로그인 화면으로 보내지 않는다", async () => {
    meNetworkDown = true;
    render(
      <SessionProvider>
        <RequireAuth>
          <p>secret</p>
        </RequireAuth>
      </SessionProvider>,
    );
    expect(await screen.findByRole("button", { name: "다시 시도" })).toBeInTheDocument();
    expect(replace).not.toHaveBeenCalled();
    expect(screen.queryByText("secret")).toBeNull();
  });

  it("error 화면에서 다시 시도하면 되살아난다", async () => {
    meNetworkDown = true;
    render(
      <SessionProvider>
        <RequireAuth>
          <p>secret</p>
        </RequireAuth>
      </SessionProvider>,
    );
    const retry = await screen.findByRole("button", { name: "다시 시도" });
    meNetworkDown = false;
    await userEvent.click(retry);
    expect(await screen.findByText("secret")).toBeInTheDocument();
  });

  it("이미 로그인한 뒤 refresh가 실패해도 authed를 유지한다", async () => {
    mount();
    await screen.findByText("authed");
    meNetworkDown = true;
    await act(() => box.ctx!.refresh());
    expect(screen.getByText("authed")).toBeInTheDocument();
  });

  it("login 뒤 me를 못 읽으면 login이 거부된다", async () => {
    meStatus = 401;
    mount();
    await screen.findByText("anon");
    meStatus = 500;
    await expect(act(() => box.ctx!.login("u", "pw"))).rejects.toBeInstanceOf(Error);
  });

  it("login 성공 뒤 resetCsrf가 불리고 me를 다시 읽는다", async () => {
    meStatus = 401;
    mount();
    await screen.findByText("anon");
    meStatus = 200;
    await act(() => box.ctx!.login("u", "pw"));
    expect(resetCsrf).toHaveBeenCalled();
    expect(meCalls()).toBe(2);
    expect(await screen.findByText("authed")).toBeInTheDocument();
  });

  it("logout 뒤 resetCsrf, anon", async () => {
    mount();
    await screen.findByText("authed");
    await act(() => box.ctx!.logout());
    expect(resetCsrf).toHaveBeenCalled();
    expect(screen.getByText("anon")).toBeInTheDocument();
  });

  it("쓰기 중 401이면 anon이 되고 호출은 ApiError로 거부된다", async () => {
    mount();
    await screen.findByText("authed");
    fetchMock.mockImplementation(async (path: string) =>
      path === "/api/csrf" ? json({ headerName: "X-CSRF-TOKEN", token: "t" }) : json({ code: "UNAUTHORIZED", message: "x" }, 401),
    );
    await act(async () => {
      await expect(api("POST", "/api/anything", {})).rejects.toBeInstanceOf(ApiError);
    });
    expect(screen.getByText("anon")).toBeInTheDocument();
  });

  it("RequireAuth는 anon이면 /login/?expired=1&next=… 로 replace한다", async () => {
    meStatus = 401;
    window.history.pushState({}, "", "/article/?id=3");
    render(
      <SessionProvider>
        <RequireAuth>
          <p>secret</p>
        </RequireAuth>
      </SessionProvider>,
    );
    await waitFor(() =>
      expect(replace).toHaveBeenCalledWith(`/login/?expired=1&next=${encodeURIComponent("/article/?id=3")}`),
    );
    expect(screen.queryByText("secret")).toBeNull();
  });

  it("endSession 직후 같은 화면에서는 expired/next로 보내지 않는다", async () => {
    path = "/mypage/";
    const { rerender } = render(
      <SessionProvider>
        <Probe />
        <RequireAuth>
          <p>보호됨</p>
        </RequireAuth>
      </SessionProvider>,
    );
    await screen.findByText("보호됨");
    act(() => box.ctx!.endSession());
    await screen.findByText("anon");
    expect(replace).not.toHaveBeenCalled();
    rerender(<></>);
  });

  it("endSession 뒤 화면을 옮겼다가 보호된 화면에 다시 오면 로그인으로 보낸다", async () => {
    path = "/mypage/";
    const tree = (
      <SessionProvider>
        <Probe />
        <RequireAuth>
          <p>보호됨</p>
        </RequireAuth>
      </SessionProvider>
    );
    const { rerender } = render(tree);
    await screen.findByText("보호됨");
    act(() => box.ctx!.endSession());
    await screen.findByText("anon");
    path = "/login/";
    rerender(<SessionProvider><Probe /></SessionProvider>);
    path = "/mypage/";
    rerender(tree);
    await waitFor(() => expect(replace).toHaveBeenCalledWith(expect.stringMatching(/^\/login\/\?expired=1&next=/)));
  });

  it("logout 뒤에는 만료 안내(expired=1)로 replace하지 않는다", async () => {
    path = "/mypage/";
    render(
      <SessionProvider>
        <Probe />
        <RequireAuth>
          <p>보호됨</p>
        </RequireAuth>
      </SessionProvider>,
    );
    await screen.findByText("보호됨");
    await act(() => box.ctx!.logout());
    await screen.findByText("anon");
    expect(replace).not.toHaveBeenCalledWith(expect.stringContaining("expired=1"));
  });
});
