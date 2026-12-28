"use client";

import { useSearchParams } from "next/navigation";
import { Suspense, useEffect, useRef, useState } from "react";
import { bodyText, CenterFrame, heading, linkPrimary } from "@/components/CenterFrame";
import { Button } from "@/components/Button";
import { Icon } from "@/components/Icon";
import { ApiError } from "@/lib/api";
import { verifyEmail, verifyEmailInfo } from "@/lib/endpoints";

type State = "loading" | "prompt" | "done" | "invalid" | "duplicate";

function Verify() {
  const token = useSearchParams().get("token") ?? "";
  const [state, setState] = useState<State>(token ? "loading" : "invalid");
  const [account, setAccount] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const submitting = useRef(false);

  // GET은 토큰 확인만 한다. 상태는 인증하기를 눌러야 바뀐다
  useEffect(() => {
    if (!token) return;
    let live = true;
    verifyEmailInfo(token).then(
      (r) => {
        if (!live) return;
        setAccount(r.account);
        setState("prompt");
      },
      (e) => {
        if (!live) return;
        if (e instanceof ApiError && e.status === 400) setState("invalid");
        else {
          setError("확인하지 못했어요. 잠시 뒤에 다시 시도해 주세요.");
          setState("prompt");
        }
      },
    );
    return () => {
      live = false;
    };
  }, [token]);

  async function onVerify() {
    if (submitting.current) return;
    submitting.current = true;
    setError(null);
    setBusy(true);
    try {
      await verifyEmail(token);
      setState("done");
    } catch (e) {
      if (e instanceof ApiError && e.status === 400) setState("invalid");
      else if (e instanceof ApiError && e.status === 409) setState("duplicate");
      else setError("인증하지 못했어요. 잠시 뒤에 다시 시도해 주세요.");
    } finally {
      submitting.current = false;
      setBusy(false);
    }
  }

  if (state === "loading") return <p role="status" className={bodyText}>링크를 확인하고 있어요</p>;
  if (state === "prompt")
    return (
      <>
        <h1 className={heading}>이메일을 인증할까요?</h1>
        {account && (
          <p className={bodyText}>
            <span className="font-mono text-sm">{account}</span> 계정의 이메일이에요.
          </p>
        )}
        {error && (
          <p role="alert" className="m-0 text-sm text-danger-ink">
            {error}
          </p>
        )}
        <Button variant="primary" loading={busy} onClick={onVerify}>
          이메일 인증하기
        </Button>
      </>
    );
  if (state === "done")
    return (
      <>
        <Icon name="check" size={32} className="text-done" />
        <h1 className={heading}>이메일 인증이 끝났어요</h1>
        <a className={linkPrimary} href="/login/">로그인</a>
      </>
    );
  return (
    <>
      <Icon name="circle-alert" size={32} className="text-danger" />
      <h1 className={heading}>{state === "duplicate" ? "이미 사용 중인 이메일이에요" : "유효하지 않거나 만료된 링크예요"}</h1>
      <p className={bodyText}>
        {state === "duplicate"
          ? "다른 계정이 이 이메일을 인증해 둬서, 이 계정에는 쓸 수 없어요."
          : "로그인한 뒤 마이페이지에서 인증 메일을 다시 보낼 수 있어요."}
      </p>
      <a className={linkPrimary} href="/login/">로그인</a>
    </>
  );
}

export default function VerifyEmailPage() {
  return (
    <CenterFrame>
      <Suspense>
        <Verify />
      </Suspense>
    </CenterFrame>
  );
}
