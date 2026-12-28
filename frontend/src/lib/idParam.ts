// 양의 정수 문자열만 id로 인정한다. 안전한 정수 범위를 넘으면 null.
export function parseId(raw: string | null): number | null {
  if (!raw || !/^\d+$/.test(raw)) return null;
  const n = Number(raw);
  return Number.isSafeInteger(n) && n > 0 ? n : null;
}
