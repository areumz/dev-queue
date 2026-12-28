"use client";

import { useEffect, useRef, useState } from "react";
import { confirmPopup, popup } from "../lib/endpoints";
import { useSession } from "../lib/session";
import { clearToday, loadToday, seoulToday } from "../lib/popupStore";
import type { PopupWord } from "../lib/types";
import { Button } from "./Button";
import { Dialog } from "./Dialog";
import { Icon } from "./Icon";

const focusRing = "focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ink";

export function TodayWordsPopup() {
  const userId = useSession().me?.id;
  const user = userId === undefined ? null : String(userId);
  const [today] = useState(() => seoulToday());
  const [words, setWords] = useState<PopupWord[] | null>(null);
  const [closed, setClosed] = useState(false);
  const [revealed, setRevealed] = useState<Set<number>>(new Set());
  const [checked, setChecked] = useState<Set<number>>(new Set());
  const [doneCount, setDoneCount] = useState<number | null>(null);
  const [error, setError] = useState(false);
  const [busy, setBusy] = useState(false);
  const busyRef = useRef(false);

  useEffect(() => {
    if (user === null) return; // 사용자가 정해지기 전에는 불러오지 않는다
    let alive = true;
    loadToday(popup, today, user)
      .then((w) => alive && setWords(w))
      .catch(() => {}); // 팝업은 필수 기능이 아니라서 실패해도 조용히 넘긴다
    return () => {
      alive = false;
    };
  }, [today, user]);

  if (!words || words.length === 0) return null;

  const toggle = (set: Set<number>, id: number) => {
    const n = new Set(set);
    if (!n.delete(id)) n.add(id);
    return n;
  };

  async function confirm() {
    if (busyRef.current) return;
    busyRef.current = true;
    setBusy(true);
    setError(false);
    const ids = words!.filter((x) => checked.has(x.id)).map((x) => x.id);
    try {
      await confirmPopup(ids);
      clearToday(today, user ?? "");
      if (ids.length > 0) setDoneCount(ids.length);
      else setClosed(true);
    } catch {
      setError(true);
    } finally {
      busyRef.current = false;
      setBusy(false);
    }
  }

  const done = doneCount !== null;
  const close = () => setClosed(true);
  return (
    <Dialog
      open={!closed}
      onClose={close}
      title={done ? `${doneCount}개를 외운 단어로 표시했어요` : `오늘 외울 단어 ${words.length}개`}
    >
      {done ? (
        <div className="flex flex-col gap-4">
          <p className="m-0 text-[15px] leading-[1.6] text-ink-2">외운 단어는 단어장에서 다시 볼 수 있어요.</p>
          <Button variant="secondary" onClick={close}>
            닫기
          </Button>
        </div>
      ) : (
        <>
          <button
            type="button"
            aria-label="닫기"
            onClick={close}
            className={`absolute right-3 top-3 flex size-11 cursor-pointer items-center justify-center rounded-lg text-icon transition-opacity duration-[120ms] active:opacity-80 ${focusRing}`}
          >
            <Icon name="x" />
          </button>
          <ul className="m-0 mb-6 list-none p-0">
            {words.map((w) => {
              const on = checked.has(w.id);
              return (
                <li key={w.id} className="flex gap-2 border-t border-line py-4 first:border-t-0">
                  <button
                    type="button"
                    role="checkbox"
                    aria-checked={on}
                    aria-label={`${w.word} 외웠어요`}
                    onClick={() => setChecked((s) => toggle(s, w.id))}
                    className={`-mt-1.5 flex size-11 shrink-0 cursor-pointer items-center justify-center transition-opacity duration-[120ms] active:opacity-80 ${focusRing}`}
                  >
                    <svg width="22" height="22" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                      <circle cx="12" cy="12" r="10" fill={on ? "var(--done)" : "var(--bg)"} stroke={on ? "var(--done)" : "var(--icon)"} strokeWidth="2" />
                      <path d="M7 12.5l3.5 3.5L17 9" stroke="var(--bg)" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" opacity={on ? 1 : 0} />
                    </svg>
                  </button>
                  <div className="min-w-0 flex-1">
                    <div className="font-mono text-xl font-medium text-ink [overflow-wrap:anywhere]">{w.word}</div>
                    <div className="flex min-h-11 items-center">
                      {revealed.has(w.id) ? (
                        <p className="m-0 text-[17px] font-medium text-ink [overflow-wrap:anywhere]">{w.meaning}</p>
                      ) : (
                        <button
                          type="button"
                          aria-label={`${w.word} 뜻 보기`}
                          onClick={() => setRevealed((s) => toggle(s, w.id))}
                          className={`min-h-11 cursor-pointer text-[15px] text-ink-2 underline underline-offset-4 hover:text-ink ${focusRing}`}
                        >
                          뜻 보기
                        </button>
                      )}
                    </div>
                    {w.contextSentence && (
                      <p className="m-0 pb-1 text-sm leading-[1.6] text-ink-2 [overflow-wrap:anywhere]">{w.contextSentence}</p>
                    )}
                  </div>
                </li>
              );
            })}
          </ul>
          {error && (
            <p role="alert" className="mb-4 mt-0 text-sm text-danger-ink">
              저장하지 못했어요. 잠시 뒤에 다시 눌러 주세요.
            </p>
          )}
          <div className="flex justify-center">
            <Button variant="primary" loading={busy} onClick={confirm} className="w-70 max-w-full">
              확인
            </Button>
          </div>
        </>
      )}
    </Dialog>
  );
}
