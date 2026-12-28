const byteLength = (s: string) => new TextEncoder().encode(s).length;

/** 서버 규칙: 8자 이상, BCrypt 한도 72바이트 이하 */
export function passwordError(pw: string): string | undefined {
  if (pw.length < 8 || byteLength(pw) > 72) return "비밀번호는 8자 이상, 72바이트 이하로 입력해 주세요(한글은 약 24자까지).";
}
