export class ApiError extends Error {
  status: number;
  code: string;
  articleId?: number;
  constructor(status: number, code: string, message: string, articleId?: number) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = code;
    this.articleId = articleId;
  }
}

type Method = "GET" | "POST" | "PUT" | "DELETE";
type Csrf = { headerName: string; token: string };

let csrf: Promise<Csrf> | null = null;
let unauthorized: (() => void) | null = null;

export function resetCsrf(): void {
  csrf = null;
}

export function onUnauthorized(handler: (() => void) | null): void {
  unauthorized = handler;
}

function getCsrf(): Promise<Csrf> {
  if (!csrf) {
    const p = fetch("/api/csrf", { credentials: "same-origin" }).then((res) => {
      if (!res.ok) throw new ApiError(res.status, "UNKNOWN", "CSRF 토큰을 받지 못했어요");
      return res.json() as Promise<Csrf>;
    });
    csrf = p;
    // 실패한 Promise를 캐시에 남기지 않는다
    p.catch(() => {
      if (csrf === p) csrf = null;
    });
  }
  return csrf;
}

async function send(method: Method, path: string, body: unknown): Promise<Response> {
  const headers: Record<string, string> = {};
  if (body !== undefined) headers["Content-Type"] = "application/json";
  if (method !== "GET") {
    const c = await getCsrf();
    headers[c.headerName] = c.token;
  }
  return fetch(path, {
    method,
    headers,
    credentials: "same-origin",
    body: body === undefined ? undefined : JSON.stringify(body),
  });
}

export async function api<T>(method: Method, path: string, body?: unknown): Promise<T> {
  let res = await send(method, path, body);
  if (res.status === 403 && method !== "GET") {
    resetCsrf();
    res = await send(method, path, body);
  }
  const text = await res.text();
  if (res.ok) {
    try {
      return (text ? JSON.parse(text) : undefined) as T;
    } catch {
      throw new ApiError(res.status, "UNKNOWN", "요청을 처리하지 못했어요");
    }
  }

  let data: { code?: string; message?: string; articleId?: number } = {};
  try {
    data = JSON.parse(text);
  } catch {
    // JSON이 아닌 본문은 UNKNOWN으로 취급
  }
  if (res.status === 401) unauthorized?.();
  throw new ApiError(res.status, data.code ?? "UNKNOWN", data.message ?? "요청을 처리하지 못했어요", data.articleId);
}
