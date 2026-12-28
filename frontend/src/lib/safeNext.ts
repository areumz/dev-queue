const HOME = "/home/";

// 같은 사이트 안 경로만 허용한다 (open redirect 방지)
export function safeNext(raw: string | null): string {
  if (!raw || raw.length > 200 || !raw.startsWith("/") || raw.startsWith("//") || raw.startsWith("/\\") || raw.startsWith("/login") || /[\u0000-\u001f\u007f\\]/.test(raw)) return HOME;
  return raw;
}
