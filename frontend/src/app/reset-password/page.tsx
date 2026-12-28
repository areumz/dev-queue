"use client";

import { useSearchParams } from "next/navigation";
import { Suspense, useEffect, useRef, useState, type FormEvent } from "react";
import { bodyText, CenterFrame, heading, linkPrimary } from "@/components/CenterFrame";
import { Button } from "@/components/Button";
import { Field, inputClass } from "@/components/Field";
import { Icon } from "@/components/Icon";
import { ApiError } from "@/lib/api";
import { passwordError } from "@/lib/password";
import { checkResetToken, resetPassword } from "@/lib/endpoints";

type State = "loading" | "form" | "done" | "invalid";

function Reset() {
  const token = useSearchParams().get("token") ?? "";
  const [state, setState] = useState<State>(token ? "loading" : "invalid");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const submitting = useRef(false);

  useEffect(() => {
    if (!token) return;
    let live = true;
    checkResetToken(token).then(
      () => live && setState("form"),
      (e) => {
        if (!live) return;
        if (e instanceof ApiError && e.status === 400) setState("invalid");
        else {
          setError("확인하지 못했어요. 잠시 뒤에 다시 시도해 주세요.");
          setState("form");
        }
      },
    );
    return () => {
      live = false;
    };
  }, [token]);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (submitting.current) return;
    setError(null);
    const pwErr = passwordError(password);
    if (pwErr) return setError(pwErr);
    submitting.current = true;
    setBusy(true);
    try {
      await resetPassword(token, password);
      setState("done");
    } catch (err) {
      if (err instanceof ApiError && err.code === "INVALID_TOKEN") setState("invalid");
      else setError(err instanceof ApiError ? err.message : "바꾸지 못했어요. 잠시 뒤에 다시 시도해 주세요.");
    } finally {
      submitting.current = false;
      setBusy(false);
    }
  }

  if (state === "loading") return <p role="status" className={bodyText}>링크를 확인하고 있어요</p>;
  if (state === "done")
    return (
      <>
        <Icon name="check" size={32} className="text-done" />
        <h1 className={heading}>비밀번호를 바꿨어요</h1>
        <p className={bodyText}>새 비밀번호로 로그인해 주세요.</p>
        <a className={linkPrimary} href="/login/">로그인</a>
      </>
    );
  if (state === "invalid")
    return (
      <>
        <Icon name="circle-alert" size={32} className="text-danger" />
        <h1 className={heading}>유효하지 않거나 만료된 링크예요</h1>
        <p className={bodyText}>재설정 링크를 다시 받아 주세요.</p>
        <a className={linkPrimary} href="/forgot-password/">재설정 링크 다시 받기</a>
      </>
    );
  return (
    <form onSubmit={onSubmit} noValidate className="flex flex-col gap-5">
      <h1 className={heading}>새 비밀번호 설정</h1>
      <Field label="새 비밀번호" hint="8자 이상. 한글은 약 24자까지 쓸 수 있어요." error={error ?? undefined}>
        <input className={inputClass} type="password" autoComplete="new-password" value={password} onChange={(e) => setPassword(e.target.value)} />
      </Field>
      <Button variant="primary" type="submit" loading={busy}>
        비밀번호 바꾸기
      </Button>
    </form>
  );
}

export default function ResetPasswordPage() {
  return (
    <CenterFrame>
      <Suspense>
        <Reset />
      </Suspense>
    </CenterFrame>
  );
}
