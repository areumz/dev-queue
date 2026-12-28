"use client";

import Link from "next/link";
import type { ReactNode } from "react";
import type { Vocabulary } from "../lib/types";
import { Icon } from "./Icon";

const focusRing = "focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ink";

// 예문 안에 단어가 그대로(대소문자 무시) 있을 때만 강조한다. React 노드로만 그린다.
function emphasize(sentence: string, word: string): ReactNode {
  // 앞뒤가 글자·숫자면 변형(running 속 run)이므로 강조하지 않는다
  const esc = word.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
  const m = new RegExp(`(?<![\\p{L}\\p{N}])${esc}(?![\\p{L}\\p{N}])`, "iu").exec(sentence);
  if (!m || !m[0]) return sentence;
  return (
    <>
      {sentence.slice(0, m.index)}
      <mark className="rounded-[3px] bg-hl px-[3px] font-bold text-inherit">{m[0]}</mark>
      {sentence.slice(m.index + m[0].length)}
    </>
  );
}

export function WordCard({
  word,
  busy,
  onToggle,
  onDelete,
  meaningHidden,
  onReveal,
  source,
}: {
  word: Vocabulary;
  busy?: boolean;
  onToggle: (w: Vocabulary) => void;
  onDelete: (w: Vocabulary) => void;
  // 단어장 전용: 뜻을 가리고 "뜻 보기"로 연다 / 출처 콘텐츠 링크
  meaningHidden?: boolean;
  onReveal?: (w: Vocabulary) => void;
  source?: { id: number; title: string };
}) {
  const done = word.memorized;
  return (
    <li className="flex gap-1.5 border-t border-line px-2 py-3 hover:bg-hover">
      <button
        type="button"
        aria-pressed={done}
        aria-label={`${word.word} 암기 완료로 표시`}
        disabled={busy}
        onClick={() => onToggle(word)}
        className={`flex size-11 shrink-0 cursor-pointer items-center justify-center transition-opacity duration-[120ms] active:opacity-80 ${focusRing}`}
      >
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" aria-hidden="true">
          <circle cx="12" cy="12" r="10" fill={done ? "var(--done)" : "var(--bg)"} stroke={done ? "var(--done)" : "var(--icon)"} strokeWidth="2" />
          <path d="M7 12.5l3.5 3.5L17 9" stroke="var(--bg)" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" opacity={done ? 1 : 0} />
        </svg>
      </button>
      <div className="flex min-w-0 flex-1 flex-col gap-1.5 py-2">
        <div className="flex flex-wrap items-baseline gap-x-3.5">
          <span className={`font-mono text-xl font-medium [overflow-wrap:anywhere] ${done ? "text-ink-3 line-through" : "text-ink"}`}>{word.word}</span>
          {meaningHidden ? (
            <button
              type="button"
              aria-label={`${word.word} 뜻 보기`}
              onClick={() => onReveal?.(word)}
              className={`-my-2.5 min-h-11 cursor-pointer px-1 text-sm text-ink-2 underline underline-offset-[3px] ${focusRing}`}
            >
              뜻 보기
            </button>
          ) : (
            <span className="min-w-0 text-base text-ink-2 [overflow-wrap:anywhere]">{word.meaning}</span>
          )}
        </div>
        {word.contextSentence && (
          <p className={`m-0 text-[15px] leading-[1.7] [overflow-wrap:anywhere] ${done ? "text-ink-3" : "text-ink-2"}`}>
            {emphasize(word.contextSentence, word.word)}
          </p>
        )}
        {source && (
          <Link
            href={`/article/?id=${source.id}`}
            className={`min-w-0 self-start py-1 text-[13px] text-ink-3 underline [overflow-wrap:anywhere] ${focusRing}`}
          >
            {source.title}
          </Link>
        )}
      </div>
      <button
        type="button"
        aria-label={`${word.word} 삭제`}
        disabled={busy}
        onClick={() => onDelete(word)}
        className={`flex size-11 shrink-0 cursor-pointer items-center justify-center text-icon transition-opacity duration-[120ms] active:opacity-80 ${focusRing}`}
      >
        <Icon name="trash" size={20} />
      </button>
    </li>
  );
}
