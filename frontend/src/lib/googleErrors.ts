// /login?google={code} 를 사용자 문구로 바꾼다. 코드는 GoogleLoginFailureHandler·GoogleAccountService·OAuthLinkController가 정한다.
const MESSAGES: Record<string, string> = {
  "email-unverified": "Google에서 이메일이 확인되지 않은 계정은 사용할 수 없어요.",
  "cannot-link": "이 이메일의 계정에는 Google을 연결할 수 없어요. 아이디로 로그인해 주세요.",
  retry: "다시 시도해 주세요.",
  "email-mismatch": "Google 계정의 이메일이 달라서 연결할 수 없어요.",
  "already-linked": "이미 다른 계정에 연결된 Google 계정이에요.",
  expired: "연결 시간이 지났어요. Google 로그인을 다시 해 주세요.",
  "too-many": "비밀번호를 여러 번 틀려 연결이 취소됐어요. Google 로그인을 다시 해 주세요.",
  failed: "Google 로그인에 실패했어요. 다시 시도해 주세요.",
};

const GENERIC = "Google 로그인에 실패했어요. 다시 시도해 주세요.";

export function googleErrorMessage(code: string): string {
  return Object.hasOwn(MESSAGES, code) ? MESSAGES[code] : GENERIC;
}
