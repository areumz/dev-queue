"use client";

import { useSession } from "@/lib/session";
import { primaryLink } from "./Header";

/** 로그인한 사용자는 내 큐로, 그 밖(불러오는 중 포함)은 가입. 서버 HTML은 가입 쪽이다 */
export function Cta() {
  const { status } = useSession();
  return status === "authed" ? (
    <a href="/queue/" className={primaryLink}>내 큐로</a>
  ) : (
    <a href="/signup/" className={primaryLink}>시작하기</a>
  );
}
