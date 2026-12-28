"use client";

import { useRouter } from "next/navigation";
import { useEffect } from "react";

// 백엔드의 Google 로그인 성공 이동(/articles)과 /oauth/link의 redirect:/articles를 /home/으로 넘긴다
export default function ArticlesRedirect() {
  const router = useRouter();
  useEffect(() => {
    router.replace("/home/");
  }, [router]);
  return null;
}
