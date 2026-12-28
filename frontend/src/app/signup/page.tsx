"use client";

import { useRouter } from "next/navigation";
import { Suspense, useEffect, useRef, useState, type FormEvent } from "react";
import { AuthFrame, noticeBase } from "@/components/AuthFrame";
import { Button } from "@/components/Button";
import { Field, inputClass } from "@/components/Field";
import { Icon } from "@/components/Icon";
import { ApiError } from "@/lib/api";
import * as endpoints from "@/lib/endpoints";
import { passwordError } from "@/lib/password";
import { useSession } from "@/lib/session";
import { MAIL_MESSAGES, ROLES } from "@/lib/accountCopy";
import type { MailStatus, Role, SignupRequest } from "@/lib/types";

type Errors = { username?: string; email?: string; password?: string };

function SignupForm() {
  const router = useRouter();
  const { status } = useSession();
  const [v, setV] = useState({ username: "", email: "", password: "", nickname: "", role: "" });
  const [errors, setErrors] = useState<Errors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [done, setDone] = useState<MailStatus | null>(null);
  const submitting = useRef(false);

  useEffect(() => {
    if (status === "authed") router.replace("/home/");
  }, [status, router]);

  if (status !== "anon") return null;

  const set = (k: keyof typeof v) => (e: { target: { value: string } }) => setV((p) => ({ ...p, [k]: e.target.value }));

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (submitting.current) return;
    setFormError(null);
    const username = v.username.trim();
    const email = v.email.trim();
    const next: Errors = {};
    if (!username) next.username = "아이디를 입력해 주세요.";
    if (!email) next.email = "이메일을 입력해 주세요.";
    else if (!/^[^\s@]+@[^\s@]+$/.test(email)) next.email = "이메일 형식이 맞지 않아요.";
    if (!v.password) next.password = "비밀번호를 입력해 주세요.";
    else {
      const pwErr = passwordError(v.password);
      if (pwErr) next.password = pwErr;
    }
    setErrors(next);
    if (Object.keys(next).length) return;

    const body: SignupRequest = { username, email, password: v.password };
    if (v.nickname.trim()) body.nickname = v.nickname.trim();
    if (v.role) body.role = v.role as Role;
    submitting.current = true;
    setBusy(true);
    try {
      const r = await endpoints.signup(body);
      setDone(r.mail.status);
    } catch (err) {
      if (err instanceof ApiError && err.code === "DUPLICATE_USERNAME") setErrors({ username: err.message });
      else if (err instanceof ApiError && err.code === "DUPLICATE_EMAIL") setErrors({ email: err.message });
      else setFormError(err instanceof ApiError ? err.message : "가입하지 못했어요. 잠시 뒤에 다시 시도해 주세요.");
    } finally {
      submitting.current = false;
      setBusy(false);
    }
  }

  if (done) {
    return (
      <div className="w-full max-w-[400px] flex flex-col gap-5">
        <h1 className="m-0 text-[28px] font-bold leading-[1.3]">가입했어요</h1>
        <p className="m-0 text-base leading-[1.7]">{MAIL_MESSAGES[done]}</p>
        <p className="m-0 text-[15px] leading-[1.7] text-ink-2">
          이메일을 인증하면 비밀번호 찾기를 쓸 수 있어요. 인증 없이도 바로 쓸 수 있어요. 가입해도 자동으로 로그인되지는 않아요.
        </p>
        <a
          href="/login/"
          className="flex items-center justify-center h-12 rounded-lg bg-ink text-bg text-[15px] font-bold transition-opacity duration-[120ms] active:opacity-80"
        >
          로그인하러 가기
        </a>
      </div>
    );
  }

  return (
    <form onSubmit={onSubmit} noValidate className="w-full max-w-[400px] flex flex-col gap-5">
      <h1 className="m-0 text-[28px] font-bold leading-[1.3]">가입하기</h1>
      {formError && (
        <div role="alert" className={`${noticeBase} border border-danger/30 bg-danger/5 text-danger-ink`}>
          <Icon name="circle-alert" size={18} className="shrink-0 mt-px" />
          <span>{formError}</span>
        </div>
      )}
      <Field label="아이디" marker="required" error={errors.username}>
        <input className={inputClass} name="username" autoComplete="username" value={v.username} onChange={set("username")} />
      </Field>
      <Field label="이메일" marker="required" error={errors.email}>
        <input className={inputClass} type="email" name="email" autoComplete="email" value={v.email} onChange={set("email")} />
      </Field>
      <Field label="비밀번호" marker="required" hint="8자 이상. 한글은 약 24자까지 쓸 수 있어요." error={errors.password}>
        <input className={inputClass} type="password" name="password" autoComplete="new-password" value={v.password} onChange={set("password")} />
      </Field>
      <div className="border-t border-line pt-5 flex flex-col gap-4">
        <p className="m-0 text-sm font-bold text-info">선택 정보</p>
        <Field label="닉네임" marker="optional">
          <input className={inputClass} name="nickname" value={v.nickname} onChange={set("nickname")} />
        </Field>
        <Field label="직군" marker="optional">
          <select className={inputClass} name="role" value={v.role} onChange={set("role")}>
            <option value="">선택 안 함</option>
            {ROLES.map(([code, label]) => (
              <option key={code} value={code}>{label}</option>
            ))}
          </select>
        </Field>
      </div>
      <Button variant="primary" type="submit" loading={busy}>가입하기</Button>
      <p className="m-0 text-sm text-ink-2">
        이미 계정이 있나요? <a className="text-ink underline underline-offset-[3px]" href="/login/">로그인</a>
      </p>
    </form>
  );
}

export default function SignupPage() {
  return (
    <AuthFrame>
      <Suspense>
        <SignupForm />
      </Suspense>
    </AuthFrame>
  );
}
