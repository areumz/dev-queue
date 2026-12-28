"use client";

import { useRef, useState, type FormEvent } from "react";
import { bodyText, CenterFrame, heading, linkSecondary } from "@/components/CenterFrame";
import { Button } from "@/components/Button";
import { Field, inputClass } from "@/components/Field";
import { forgotPassword } from "@/lib/endpoints";

export default function ForgotPasswordPage() {
  const [email, setEmail] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [sent, setSent] = useState(false);
  const [busy, setBusy] = useState(false);
  const submitting = useRef(false);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (submitting.current) return;
    const v = email.trim();
    if (!/^[^\s@]+@[^\s@]+$/.test(v)) {
      setError("이메일 형식을 확인해 주세요.");
      return;
    }
    submitting.current = true;
    setError(null);
    setBusy(true);
    try {
      await forgotPassword(v);
      setSent(true); // 가입 여부와 상관없이 같은 문구
    } catch {
      setError("보내지 못했어요. 잠시 뒤에 다시 시도해 주세요.");
    } finally {
      submitting.current = false;
      setBusy(false);
    }
  }

  return (
    <CenterFrame>
      {sent ? (
        <>
          <h1 className={heading}>메일을 확인해 주세요</h1>
          <p className={bodyText}>입력한 이메일로 가입한 계정이 있으면 재설정 링크를 보냈어요. 스팸함도 확인해 주세요.</p>
          <a className={linkSecondary} href="/login/">로그인으로 돌아가기</a>
        </>
      ) : (
        <form onSubmit={onSubmit} noValidate className="flex flex-col gap-5">
          <h1 className={heading}>비밀번호 찾기</h1>
          <p className={bodyText}>가입한 이메일을 입력하면 재설정 링크를 보내 드려요.</p>
          <Field label="이메일" error={error ?? undefined}>
            <input className={inputClass} type="email" autoComplete="email" maxLength={255} value={email} onChange={(e) => setEmail(e.target.value)} />
          </Field>
          <Button variant="primary" type="submit" loading={busy}>
            재설정 링크 받기
          </Button>
          <a className="min-h-11 flex items-center justify-center text-sm text-ink-2" href="/login/">로그인으로 돌아가기</a>
        </form>
      )}
    </CenterFrame>
  );
}
