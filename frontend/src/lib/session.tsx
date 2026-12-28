"use client";

import { usePathname, useRouter } from "next/navigation";
import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from "react";
import { Button } from "../components/Button";
import { EmptyState } from "../components/EmptyState";
import { ApiError, onUnauthorized } from "./api";
import * as endpoints from "./endpoints";
import type { Me } from "./types";

// 전역 인증 상태 관리 및 보호 페이지 접근 제어 컴포넌트

// error: 로그인 여부를 확인하지 못함(네트워크 끊김, 서버 오류). 로그아웃된 것이 아니다
type Status = "loading" | "anon" | "authed" | "error";
type Session = {
  me: Me | null;
  status: Status;
  login(username: string, password: string): Promise<void>;
  logout(): Promise<void>;
  refresh(): Promise<void>;
  /** 탈퇴처럼 서버가 세션을 끝낸 뒤: 로그인 화면으로 이동하는 중이므로 RequireAuth가 next를 붙여 되돌리지 않게 한다 */
  endSession(): void;
  /** endSession 직후 같은 화면에 머무는 동안만 true */
  ending: boolean;
};

const Ctx = createContext<Session | null>(null);

// 전역 로그인 상태 관리
export function SessionProvider({ children }: { children: ReactNode }) {
  const [me, setMe] = useState<Me | null>(null);
  const [status, setStatus] = useState<Status>("loading");
  const pathname = usePathname();
  const [endedAt, setEndedAt] = useState<string | null>(null);

  const anon = useCallback(() => {
    setMe(null);
    setStatus("anon");
  }, []);

  // 401만 로그아웃으로 본다. 그 밖의 실패는 error(이미 로그인했다면 유지)로 두고 돌려준다.
  const load = useCallback(async (): Promise<unknown> => {
    try {
      setMe(await endpoints.me());
      setStatus("authed");
      return null;
    } catch (e) {
      if (e instanceof ApiError && e.status === 401) {
        anon();
        return null;
      }
      setStatus((s) => (s === "authed" ? s : "error"));
      return e;
    }
  }, [anon]);

  const refresh = useCallback(async () => {
    setStatus((s) => (s === "error" ? "loading" : s));
    await load();
  }, [load]);

  // 로그인 화면 등으로 옮겨 가면 표시를 푼다(뒤로 가기로 보호 화면에 오면 다시 로그인으로 보낸다)
  if (endedAt !== null && endedAt !== pathname) setEndedAt(null);

  useEffect(() => {
    onUnauthorized(anon);
    // eslint-disable-next-line react-hooks/set-state-in-effect -- 처음 한 번 서버에서 로그인 상태를 읽는다
    void load();
    return () => onUnauthorized(null);
  }, [anon, load]);

  const value = useMemo<Session>(
    () => ({
      me,
      status,
      refresh,
      endSession: () => {
        setEndedAt(pathname);
        anon();
      },
      ending: endedAt !== null && endedAt === pathname,
      login: async (u, p) => {
        await endpoints.login(u, p);
        const failed = await load();
        if (failed) throw failed;
      },
      logout: async () => {
        try {
          await endpoints.logout();
        } finally {
          // 로그인 화면으로 가는 중이므로 RequireAuth가 만료 안내를 붙이지 않게 한다
          setEndedAt(pathname);
          anon();
        }
      },
    }),
    [me, status, refresh, load, anon, pathname, endedAt],
  );
  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}

// 컴포넌트에서 로그인 상태와 관련 함수 사용
export function useSession(): Session {
  const s = useContext(Ctx);
  if (!s) throw new Error("SessionProvider 안에서만 쓸 수 있어요");
  return s;
}

// 로그인한 사용자만 페이지에 접근하도록 보호
export function RequireAuth({ children }: { children: ReactNode }) {
  const { status, ending, refresh } = useSession();
  const router = useRouter();
  const pathname = usePathname();

  useEffect(() => {
    if (status !== "anon" || ending) return;
    const next = pathname + window.location.search;
    router.replace(`/login/?expired=1&next=${encodeURIComponent(next)}`);
  }, [status, ending, pathname, router]);

  if (status === "error")
    return (
      <EmptyState
        title="로그인 상태를 확인하지 못했어요"
        body="네트워크나 서버 문제일 수 있어요. 로그아웃된 것은 아니에요."
        action={
          <Button variant="secondary" onClick={() => void refresh()}>
            다시 시도
          </Button>
        }
      />
    );
  if (status !== "authed") return <div role="status" aria-busy="true" aria-label="불러오는 중" className="min-h-screen" />;
  return <>{children}</>;
}
