"use client";

import { useRouter, useSearchParams } from "next/navigation";
import { Suspense, useEffect, useRef, useState, type FormEvent } from "react";
import { AuthFrame, noticeBase } from "@/components/AuthFrame";
import { Button } from "@/components/Button";
import { Field, inputClass } from "@/components/Field";
import { Icon } from "@/components/Icon";
import { ApiError } from "@/lib/api";
import { googleErrorMessage } from "@/lib/googleErrors";
import { safeNext } from "@/lib/safeNext";
import { useSession } from "@/lib/session";

const lnk = "text-ink underline underline-offset-[3px]";
const errBox = `${noticeBase} border border-danger/30 bg-danger/5 text-danger-ink`;

function LoginForm() {
  const params = useSearchParams();
  const router = useRouter();
  const { login, status } = useSession();
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const submitting = useRef(false);
  const next = params.get("next");

  // 로그인 뒤 이동은 이 effect 하나만 한다(제출 직후와 이미 로그인한 방문자 모두)
  useEffect(() => {
    if (status === "authed") router.replace(safeNext(next));
  }, [status, router, next]);

  if (status !== "anon") return null;

  const google = params.get("google");

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (submitting.current) return;
    submitting.current = true;
    setError(null);
    setBusy(true);
    try {
      await login(username.trim(), password);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "로그인하지 못했어요. 잠시 뒤에 다시 시도해 주세요.");
    } finally {
      submitting.current = false;
      setBusy(false);
    }
  }

  return (
    <form onSubmit={onSubmit} noValidate className="w-full max-w-[360px] flex flex-col gap-5">
      <h1 className="m-0 text-[28px] font-bold leading-[1.3]">로그인</h1>
      {params.get("expired") && (
        <div role="status" className={`${noticeBase} bg-seg text-ink`}>
          로그인이 만료됐어요. 다시 로그인해 주세요.
        </div>
      )}
      {params.get("withdrawn") && (
        <div role="status" className={`${noticeBase} bg-seg text-done-ink`}>
          탈퇴가 완료됐어요. 그동안 이용해 주셔서 감사합니다.
        </div>
      )}
      {params.get("reset") && (
        <div role="status" className={`${noticeBase} bg-seg text-done-ink`}>
          비밀번호를 바꿨어요. 새 비밀번호로 로그인해 주세요.
        </div>
      )}
      {google && (
        <div role="alert" className={errBox}>
          <Icon name="circle-alert" size={18} className="shrink-0 mt-px" />
          <span>{googleErrorMessage(google)}</span>
        </div>
      )}
      {error && (
        <div role="alert" className={errBox}>
          <Icon name="circle-alert" size={18} className="shrink-0 mt-px" />
          <span>{error}</span>
        </div>
      )}
      <Field label="아이디">
        <input className={inputClass} name="username" autoComplete="username" value={username} onChange={(e) => setUsername(e.target.value)} />
      </Field>
      <Field label="비밀번호">
        <input className={inputClass} type="password" name="password" autoComplete="current-password" value={password} onChange={(e) => setPassword(e.target.value)} />
      </Field>
      <Button variant="primary" type="submit" loading={busy}>
        {busy ? "로그인 중" : "로그인"}
      </Button>
      <div className="flex items-center gap-3 text-[13px] text-ink-3">
        <span className="flex-1 h-px bg-line" />또는<span className="flex-1 h-px bg-line" />
      </div>
      <a
        href="/oauth2/authorization/google"
        className="flex items-center justify-center gap-[10px] h-12 rounded-lg border border-line-input bg-bg text-ink text-[15px] font-bold transition-opacity duration-[120ms] active:opacity-80"
      >
        {/* eslint-disable-next-line @next/next/no-img-element */}
        <img src="/google.svg" alt="" width={18} height={18} />
        Google로 로그인
      </a>
      <div className="flex justify-between flex-wrap gap-x-4 gap-y-2 text-sm text-ink-2">
        <a className={`${lnk} py-[10px]`} href="/forgot-password/">비밀번호를 잊으셨나요?</a>
        <span className="py-[10px]">
          계정이 없나요? <a className={lnk} href="/signup/">가입하기</a>
        </span>
      </div>
      <a className="self-center py-2 text-[13px] text-ink-3 underline underline-offset-[3px]" href="/privacy">개인정보처리방침</a>
    </form>
  );
}

export default function LoginPage() {
  return (
    <AuthFrame>
      <Suspense>
        <LoginForm />
      </Suspense>
    </AuthFrame>
  );
}
