import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError, api, onUnauthorized, resetCsrf } from "./api";

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
const csrf = (token = "t1") => json({ headerName: "X-CSRF-TOKEN", token });

let fetchMock: ReturnType<typeof vi.fn>;
const calls = (path: string) => fetchMock.mock.calls.filter((c) => c[0] === path);

beforeEach(() => {
  resetCsrf();
  onUnauthorized(null);
  fetchMock = vi.fn();
  vi.stubGlobal("fetch", fetchMock);
});
afterEach(() => vi.unstubAllGlobals());

describe("api", () => {
  it("GET은 CSRF를 요청하지 않는다", async () => {
    fetchMock.mockResolvedValueOnce(json([]));
    await api("GET", "/api/articles");
    expect(fetchMock).toHaveBeenCalledTimes(1);
    expect(calls("/api/csrf")).toHaveLength(0);
  });

  it("첫 POST 전에 GET /api/csrf를 한 번 부르고 응답 headerName 헤더에 토큰을 싣는다", async () => {
    fetchMock.mockResolvedValueOnce(csrf("abc")).mockResolvedValueOnce(new Response(null, { status: 204 }));
    await api("POST", "/api/logout");
    expect(calls("/api/csrf")).toHaveLength(1);
    const init = fetchMock.mock.calls[1][1] as RequestInit;
    expect((init.headers as Record<string, string>)["X-CSRF-TOKEN"]).toBe("abc");
    expect(init.credentials).toBe("same-origin");
  });

  it("두 번째 POST는 토큰을 다시 받지 않는다", async () => {
    fetchMock
      .mockResolvedValueOnce(csrf())
      .mockResolvedValueOnce(new Response(null, { status: 204 }))
      .mockResolvedValueOnce(new Response(null, { status: 204 }));
    await api("POST", "/api/a");
    await api("POST", "/api/b");
    expect(calls("/api/csrf")).toHaveLength(1);
  });

  it("동시에 보낸 POST는 GET /api/csrf를 한 번만 부른다", async () => {
    fetchMock.mockImplementation(async (path: string) =>
      path === "/api/csrf" ? csrf() : new Response(null, { status: 204 }),
    );
    await Promise.all([api("POST", "/api/a"), api("POST", "/api/b")]);
    expect(calls("/api/csrf")).toHaveLength(1);
  });

  it("resetCsrf 뒤 POST는 토큰을 다시 받는다", async () => {
    fetchMock.mockImplementation(async (path: string) =>
      path === "/api/csrf" ? csrf() : new Response(null, { status: 204 }),
    );
    await api("POST", "/api/a");
    resetCsrf();
    await api("POST", "/api/b");
    expect(calls("/api/csrf")).toHaveLength(2);
  });

  it("403이면 토큰을 다시 받아 같은 요청을 한 번만 재시도한다(두 번째도 403이면 ApiError(status 403))", async () => {
    fetchMock
      .mockResolvedValueOnce(csrf("old"))
      .mockResolvedValueOnce(json({ code: "FORBIDDEN", message: "x" }, 403))
      .mockResolvedValueOnce(csrf("new"))
      .mockResolvedValueOnce(new Response(null, { status: 204 }));
    await api("POST", "/api/a", { x: 1 });
    const retry = fetchMock.mock.calls[3][1] as RequestInit;
    expect((retry.headers as Record<string, string>)["X-CSRF-TOKEN"]).toBe("new");

    resetCsrf();
    fetchMock.mockReset();
    fetchMock
      .mockResolvedValueOnce(csrf())
      .mockResolvedValueOnce(json({ code: "FORBIDDEN", message: "x" }, 403))
      .mockResolvedValueOnce(csrf())
      .mockResolvedValueOnce(json({ code: "FORBIDDEN", message: "x" }, 403));
    await expect(api("POST", "/api/a")).rejects.toMatchObject({ status: 403 });
    expect(fetchMock).toHaveBeenCalledTimes(4);
  });

  it("401이면 onUnauthorized handler를 부르고 ApiError를 던진다", async () => {
    const handler = vi.fn();
    onUnauthorized(handler);
    fetchMock.mockResolvedValueOnce(json({ code: "UNAUTHORIZED", message: "x" }, 401));
    await expect(api("GET", "/api/me")).rejects.toBeInstanceOf(ApiError);
    expect(handler).toHaveBeenCalledTimes(1);
  });

  it("409 중복 저장 본문의 articleId를 ApiError.articleId에 담는다", async () => {
    fetchMock
      .mockResolvedValueOnce(csrf())
      .mockResolvedValueOnce(json({ code: "DUPLICATE_ARTICLE", message: "m", articleId: 7 }, 409));
    await expect(api("POST", "/api/articles", {})).rejects.toMatchObject({
      status: 409,
      code: "DUPLICATE_ARTICLE",
      articleId: 7,
    });
  });

  it("JSON이 아닌 500 본문은 ApiError(code 'UNKNOWN')", async () => {
    fetchMock.mockResolvedValueOnce(new Response("<html>oops</html>", { status: 500 }));
    await expect(api("GET", "/api/me")).rejects.toMatchObject({ status: 500, code: "UNKNOWN" });
  });

  it("204는 undefined", async () => {
    fetchMock.mockResolvedValueOnce(csrf()).mockResolvedValueOnce(new Response(null, { status: 204 }));
    await expect(api("PUT", "/api/x")).resolves.toBeUndefined();
  });

  it("body는 JSON으로 직렬화하고 Content-Type을 application/json으로 보낸다", async () => {
    fetchMock.mockResolvedValueOnce(csrf()).mockResolvedValueOnce(json({ ok: 1 }));
    await api("POST", "/api/x", { a: 1 });
    const init = fetchMock.mock.calls[1][1] as RequestInit;
    expect(init.body).toBe('{"a":1}');
    expect((init.headers as Record<string, string>)["Content-Type"]).toBe("application/json");
  });

  it("2xx인데 본문이 JSON이 아니면 ApiError UNKNOWN", async () => {
    fetchMock.mockResolvedValueOnce(new Response("<html>", { status: 200 }));
    await expect(api("GET", "/api/x")).rejects.toMatchObject({ name: "ApiError", code: "UNKNOWN", status: 200 });
  });
});
