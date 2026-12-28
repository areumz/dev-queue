// http/https 주소만 허용한다. 공백이 섞인 값은 거절한다
export function isHttpUrl(s: string): boolean {
  if (!s || /\s/.test(s)) return false;
  try {
    const p = new URL(s).protocol;
    return p === "http:" || p === "https:";
  } catch {
    return false;
  }
}
