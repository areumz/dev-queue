import type { MailStatus, Role } from "./types";

// Role.java의 label
export const ROLES: [Role, string][] = [
  ["FRONTEND", "프론트엔드 개발자"],
  ["BACKEND", "백엔드 개발자"],
  ["APP", "앱 개발자"],
  ["WEB", "웹 개발자"],
  ["FULLSTACK", "풀스택 개발자"],
  ["DATA", "데이터 엔지니어"],
  ["PUBLISHER", "웹 퍼블리셔"],
  ["ETC", "기타"],
];

// VerificationMessages.java와 같은 문구
export const MAIL_MESSAGES: Record<MailStatus, string> = {
  SENT: "인증 메일을 보냈어요. 스팸함도 확인해 주세요.",
  SKIPPED: "인증할 이메일이 없거나 이미 인증됐어요.",
  RATE_LIMITED: "인증 메일을 너무 자주 요청했어요. 1시간 뒤에 다시 시도해 주세요.",
  FAILED: "인증 메일을 보내지 못했어요. 마이페이지에서 다시 보내 주세요.",
};
