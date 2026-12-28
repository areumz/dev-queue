"use client";

import { useRouter, useSearchParams } from "next/navigation";
import { Suspense, useRef, useState, type FormEvent, type ReactNode } from "react";
import { Button } from "../../../components/Button";
import { Dialog } from "../../../components/Dialog";
import { Field, inputClass } from "../../../components/Field";
import { Icon } from "../../../components/Icon";
import { MAIL_MESSAGES, ROLES } from "../../../lib/accountCopy";
import { ApiError } from "../../../lib/api";
import * as endpoints from "../../../lib/endpoints";
import { googleErrorMessage } from "../../../lib/googleErrors";
import { passwordError } from "../../../lib/password";
import { useSession } from "../../../lib/session";
import type { ProfileRequest, Role } from "../../../lib/types";

// UserService.WITHDRAW_PHRASE와 같은 값
const WITHDRAW_PHRASE = "탈퇴합니다";
const NETWORK = "요청하지 못했어요. 잠시 뒤에 다시 시도해 주세요.";
const box = "flex gap-2 items-start rounded-lg px-4 py-3 text-sm leading-[1.5] min-w-0 [overflow-wrap:anywhere]";

function Notice({ tone, children }: { tone: "ok" | "bad" | "info"; children: ReactNode }) {
  const cls = tone === "bad" ? "border border-danger/30 bg-danger/5 text-danger-ink" : tone === "ok" ? "bg-seg text-done-ink" : "bg-seg text-ink";
  return (
    <div role={tone === "bad" ? "alert" : "status"} className={`${box} ${cls}`}>
      <Icon name={tone === "bad" ? "circle-alert" : tone === "ok" ? "check" : "circle-alert"} size={18} className="shrink-0 mt-px" />
      <span className="min-w-0">{children}</span>
    </div>
  );
}

function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section className="flex flex-col gap-4 border-t border-line pt-8">
      <h2 className="m-0 text-lg font-bold">{title}</h2>
      {children}
    </section>
  );
}

const msg = (e: unknown) => (e instanceof ApiError ? e.message : NETWORK);

function Profile() {
  const { me, refresh } = useSession();
  const [nickname, setNickname] = useState(me?.nickname ?? "");
  const [role, setRole] = useState<string>(me?.role ?? "");
  const [roleDetail, setRoleDetail] = useState(me?.roleDetail ?? "");
  const [email, setEmail] = useState(me?.email ?? "");
  const [errors, setErrors] = useState<{ nickname?: string; email?: string }>({});
  const [result, setResult] = useState<{ tone: "ok" | "bad"; text: string } | null>(null);
  const [busy, setBusy] = useState(false);
  const submitting = useRef(false);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (submitting.current || !me) return;
    setResult(null);
    const nick = nickname.trim();
    const mail = email.trim();
    const next: typeof errors = {};
    if (!nick && me.nickname) next.nickname = "닉네임을 입력해 주세요.";
    if (!mail && me.email) next.email = "이메일을 입력해 주세요.";
    else if (mail && !/^[^\s@]+@[^\s@]+$/.test(mail)) next.email = "이메일 형식을 확인해 주세요.";
    setErrors(next);
    if (Object.keys(next).length) return;

    const req: ProfileRequest = {};
    if (nick) req.nickname = nick;
    if (role) req.role = role as Role;
    if (role === "ETC" && roleDetail.trim()) req.roleDetail = roleDetail.trim();
    if (mail && mail !== me.email) req.email = mail;
    submitting.current = true;
    setBusy(true);
    try {
      const r = await endpoints.updateProfile(req);
      await refresh();
      setResult({
        tone: "ok",
        text: r.emailChanged && r.mail ? `이메일을 바꿨어요. ${MAIL_MESSAGES[r.mail.status]}` : "저장했어요.",
      });
    } catch (err) {
      if (err instanceof ApiError && err.code === "DUPLICATE_EMAIL") setErrors({ email: err.message });
      else setResult({ tone: "bad", text: msg(err) });
    } finally {
      submitting.current = false;
      setBusy(false);
    }
  }

  return (
    <Section title="프로필">
      <form onSubmit={onSubmit} noValidate className="flex flex-col gap-5">
        <Field label="닉네임" error={errors.nickname}>
          <input className={inputClass} maxLength={255} autoComplete="nickname" value={nickname} onChange={(e) => setNickname(e.target.value)} />
        </Field>
        <Field label="직군">
          <select className={inputClass} value={role} onChange={(e) => setRole(e.target.value)}>
            {!me?.role && <option value="">선택 안 함</option>}
            {ROLES.map(([code, label]) => (
              <option key={code} value={code}>{label}</option>
            ))}
          </select>
        </Field>
        {role === "ETC" && (
          <Field label="직군 상세">
            <input className={inputClass} maxLength={255} value={roleDetail} onChange={(e) => setRoleDetail(e.target.value)} />
          </Field>
        )}
        <Field label="이메일" hint="바꾸면 새 주소로 인증 메일을 보내고, 인증 상태는 다시 확인해요." error={errors.email}>
          <input className={inputClass} type="email" maxLength={255} autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} />
        </Field>
        {result && <Notice tone={result.tone}>{result.text}</Notice>}
        <Button variant="primary" type="submit" loading={busy} className="self-start">저장</Button>
      </form>
    </Section>
  );
}

function EmailStatus() {
  const { me } = useSession();
  const [note, setNote] = useState<{ tone: "ok" | "bad" | "info"; text: string } | null>(null);
  const [busy, setBusy] = useState(false);
  const sending = useRef(false);
  if (!me) return null;

  async function resend() {
    if (sending.current) return;
    sending.current = true;
    setBusy(true);
    setNote(null);
    try {
      const r = await endpoints.resendVerification();
      setNote({ tone: r.mail.status === "SENT" ? "ok" : "bad", text: MAIL_MESSAGES[r.mail.status] });
    } catch (err) {
      const limited = err instanceof ApiError && err.code === "RATE_LIMITED";
      setNote({ tone: "bad", text: limited ? MAIL_MESSAGES.RATE_LIMITED : msg(err) });
    } finally {
      sending.current = false;
      setBusy(false);
    }
  }

  return (
    <Section title="이메일 인증">
      {!me.email ? (
        <p className="m-0 text-[15px] text-ink-2">등록된 이메일이 없어요. 위에서 이메일을 입력해 저장해 주세요.</p>
      ) : (
        <>
          <p className="m-0 flex min-w-0 items-start gap-2 text-[15px] [overflow-wrap:anywhere]">
            <Icon name={me.emailVerified ? "check" : "circle-alert"} size={18} className={`shrink-0 mt-[3px] ${me.emailVerified ? "text-done-ink" : "text-danger-ink"}`} />
            <span className="min-w-0">
              <span className="font-mono text-sm">{me.email}</span>{" "}
              {me.emailVerified ? "인증됐어요" : "아직 인증하지 않았어요"}
            </span>
          </p>
          {!me.emailVerified && (
            <Button variant="secondary" loading={busy} onClick={resend} className="self-start">인증 메일 다시 보내기</Button>
          )}
        </>
      )}
      {note && <Notice tone={note.tone}>{note.text}</Notice>}
    </Section>
  );
}

function GoogleSection() {
  const { me } = useSession();
  const code = useSearchParams().get("google");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const starting = useRef(false);
  if (!me) return null;

  async function connect() {
    if (starting.current) return;
    starting.current = true;
    setBusy(true);
    setError(null);
    try {
      await endpoints.startGoogleLink();
      // GoogleLinkApiController: 연결 의도를 세션에 둔 뒤 프론트가 Google 로그인으로 보낸다. 돌아오면 /mypage?google=linked|코드
      // 링크 시작 POST가 성공한 뒤 Spring이 서빙하는 OAuth 경로로 전체 페이지 이동한다(Next 경로가 아님)
      // eslint-disable-next-line @next/next/no-location-assign-relative-destination
      window.location.assign("/oauth2/authorization/google");
    } catch (err) {
      setError(msg(err));
      starting.current = false;
      setBusy(false);
    }
  }

  return (
    <Section title="Google 연결">
      {code && (code === "linked" ? <Notice tone="ok">Google 계정을 연결했어요.</Notice> : <Notice tone="bad">{googleErrorMessage(code)}</Notice>)}
      {me.googleLinked ? (
        <p className="m-0 flex items-center gap-2 text-[15px]">
          <Icon name="check" size={18} className="text-done-ink" />
          Google 계정이 연결돼 있어요.
        </p>
      ) : (
        <>
          <p className="m-0 text-[15px] text-ink-2">연결하면 Google로 바로 로그인할 수 있어요. 인증한 이메일이 같아야 해요.</p>
          <Button variant="secondary" loading={busy} onClick={connect} className="self-start">Google 계정 연결</Button>
        </>
      )}
      {error && <Notice tone="bad">{error}</Notice>}
    </Section>
  );
}

function PasswordSection() {
  const [current, setCurrent] = useState("");
  const [next, setNext] = useState("");
  const [errors, setErrors] = useState<{ current?: string; next?: string }>({});
  const [done, setDone] = useState(false);
  const [failure, setFailure] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const submitting = useRef(false);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (submitting.current) return;
    setDone(false);
    setFailure(null);
    const errs: typeof errors = {};
    if (!current) errs.current = "현재 비밀번호를 입력해 주세요.";
    const pwErr = passwordError(next);
    if (pwErr) errs.next = pwErr;
    setErrors(errs);
    if (Object.keys(errs).length) return;
    submitting.current = true;
    setBusy(true);
    try {
      await endpoints.changePassword(current, next);
      setCurrent("");
      setNext("");
      setDone(true);
    } catch (err) {
      // 현재 비밀번호가 틀려도 400 WRONG_PASSWORD(401 아님)
      if (err instanceof ApiError && err.code === "WRONG_PASSWORD") setErrors({ current: err.message });
      else if (err instanceof ApiError && err.status === 400) setErrors({ next: err.message });
      else setFailure(msg(err));
    } finally {
      submitting.current = false;
      setBusy(false);
    }
  }

  return (
    <Section title="비밀번호 변경">
      <form onSubmit={onSubmit} noValidate className="flex flex-col gap-5">
        <Field label="현재 비밀번호" error={errors.current}>
          <input className={inputClass} type="password" autoComplete="current-password" value={current} onChange={(e) => setCurrent(e.target.value)} />
        </Field>
        <Field label="새 비밀번호" hint="8자 이상. 한글은 약 24자까지 쓸 수 있어요." error={errors.next}>
          <input className={inputClass} type="password" autoComplete="new-password" value={next} onChange={(e) => setNext(e.target.value)} />
        </Field>
        {done && <Notice tone="ok">비밀번호를 바꿨어요.</Notice>}
        {failure && <Notice tone="bad">{failure}</Notice>}
        <Button variant="primary" type="submit" loading={busy} className="self-start">비밀번호 바꾸기</Button>
      </form>
    </Section>
  );
}

function WithdrawSection() {
  const { me, endSession } = useSession();
  const router = useRouter();
  const [open, setOpen] = useState(false);
  const [value, setValue] = useState("");
  const [error, setError] = useState<string | undefined>();
  const [busy, setBusy] = useState(false);
  const submitting = useRef(false);
  const input = useRef<HTMLInputElement>(null);
  if (!me) return null;
  const usesPassword = me.hasPassword;

  function close() {
    setOpen(false);
    setValue("");
    setError(undefined);
  }

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (submitting.current) return;
    if (!value.trim()) {
      setError(usesPassword ? "비밀번호를 입력해 주세요." : "확인 문구를 입력해 주세요.");
      return;
    }
    submitting.current = true;
    setBusy(true);
    setError(undefined);
    try {
      await endpoints.withdraw(usesPassword ? { password: value } : { confirmPhrase: value });
      // 서버 세션이 끝났다. RequireAuth가 next를 붙여 되돌리지 않도록 알리고 로그인 화면으로 간다
      endSession();
      router.replace("/login/?withdrawn=1");
    } catch (err) {
      if (err instanceof ApiError && (err.code === "WRONG_PASSWORD" || err.code === "WRONG_CONFIRM_PHRASE")) setError(err.message);
      else setError(msg(err));
      submitting.current = false;
      setBusy(false);
    }
  }

  return (
    <Section title="탈퇴">
      <p className="m-0 text-[15px] leading-[1.7] text-ink-2">
        탈퇴하면 저장한 콘텐츠와 단어가 모두 삭제되고 되돌릴 수 없어요.
      </p>
      <Button variant="secondary" onClick={() => setOpen(true)} className="self-start">탈퇴하기</Button>
      <Dialog open={open} onClose={() => !busy && close()} title="정말 탈퇴할까요?" initialFocusRef={input}>
        <form onSubmit={onSubmit} noValidate className="flex flex-col gap-4">
          <p className="m-0 text-sm leading-[1.6] text-ink-2">
            저장한 콘텐츠와 단어가 모두 삭제되고 되돌릴 수 없어요.
            {usesPassword ? " 비밀번호를 입력해 확인해 주세요." : <> 확인을 위해 <b className="text-ink">{WITHDRAW_PHRASE}</b>를 그대로 입력해 주세요.</>}
          </p>
          <Field label={usesPassword ? "비밀번호" : "확인 문구"} error={error}>
            <input
              ref={input}
              className={inputClass}
              type={usesPassword ? "password" : "text"}
              autoComplete={usesPassword ? "current-password" : "off"}
              value={value}
              onChange={(e) => setValue(e.target.value)}
            />
          </Field>
          <div className="flex justify-end gap-2">
            <Button variant="text" onClick={close} disabled={busy}>취소</Button>
            <Button variant="danger" type="submit" loading={busy}>탈퇴하기</Button>
          </div>
        </form>
      </Dialog>
    </Section>
  );
}

function MyPageBody() {
  const { me } = useSession();
  if (!me) return null;
  return (
    <div className="mx-auto flex w-full max-w-[640px] flex-col gap-8 px-4 pt-6 pb-20 sm:px-8">
      <h1 className="m-0 text-[28px] font-bold leading-[1.35]">마이페이지</h1>
      <Profile />
      <EmailStatus />
      <GoogleSection />
      {me.hasPassword && <PasswordSection />}
      <WithdrawSection />
    </div>
  );
}

export default function MyPage() {
  return (
    <Suspense>
      <MyPageBody />
    </Suspense>
  );
}
