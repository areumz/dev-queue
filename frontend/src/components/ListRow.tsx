import Link from "next/link";
import { contentType, host } from "../lib/articleView";
import type { Article, ReadStatus } from "../lib/types";
import { Icon } from "./Icon";

export const STATUS_LABEL: Record<ReadStatus, string> = { WAITING: "대기", IN_PROGRESS: "진행 중", DONE: "완료" };
const TO_LABEL: Record<ReadStatus, string> = { WAITING: "대기로", IN_PROGRESS: "진행 중으로", DONE: "완료로" };
export const NEXT_STATUS: Record<ReadStatus, ReadStatus> = { WAITING: "IN_PROGRESS", IN_PROGRESS: "DONE", DONE: "WAITING" };

const focusRing = "focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ink";

export function savedLabel(createdAt: string | null | undefined): string | null {
  if (!createdAt) return null;
  const t = new Date(createdAt).getTime();
  if (Number.isNaN(t)) return null;
  const min = Math.floor((Date.now() - t) / 60000);
  if (min < 1) return "방금 전 저장";
  if (min < 60) return `${min}분 전 저장`;
  if (min < 60 * 24) return `${Math.floor(min / 60)}시간 전 저장`;
  const day = Math.floor(min / (60 * 24));
  if (day < 7) return `${day}일 전 저장`;
  if (day < 30) return `${Math.floor(day / 7)}주 전 저장`;
  return `${createdAt.slice(0, 10).replaceAll("-", ".")} 저장`;
}

function StatusIcon({ status }: { status: ReadStatus }) {
  if (status === "DONE")
    return (
      <svg width="22" height="22" viewBox="0 0 24 24" fill="none" aria-hidden="true">
        <circle cx="12" cy="12" r="10" fill="var(--done)" />
        <path d="M7 12.5l3.5 3.5L17 9" stroke="var(--bg)" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" />
      </svg>
    );
  if (status === "IN_PROGRESS")
    return (
      <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="var(--ink)" strokeWidth="2" aria-hidden="true">
        <circle cx="12" cy="12" r="9" />
        <path d="M12 3a9 9 0 0 1 0 18z" fill="var(--ink)" />
      </svg>
    );
  return (
    <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="var(--icon)" strokeWidth="2" aria-hidden="true">
      <circle cx="12" cy="12" r="9" strokeDasharray="3.4 3.4" />
    </svg>
  );
}

// 목록 한 줄. 상태 변경 로직은 부모가 갖는다(내 큐, 홈의 다음 차례에서 같이 쓴다).
export function ListRow({
  article,
  onCycleStatus,
  folding,
}: {
  article: Article;
  onCycleStatus: (article: Article) => void;
  folding?: boolean;
}) {
  const { status } = article;
  const done = status === "DONE";
  const saved = savedLabel(article.createdAt);
  return (
    <li
      className={`grid transition-[grid-template-rows,opacity] duration-150 ease-(--ease) ${folding ? "grid-rows-[0fr] opacity-0" : "grid-rows-[1fr]"}`}
      data-folding={folding || undefined}
    >
      <div className="min-h-0 overflow-hidden">
        <div className="flex items-center gap-1.5 border-t border-line py-1 pr-4 pl-2 hover:bg-hover">
          <button
            type="button"
            aria-label={`${STATUS_LABEL[status]}, 눌러서 ${TO_LABEL[NEXT_STATUS[status]]}`}
            onClick={() => onCycleStatus(article)}
            className={`flex size-11 shrink-0 cursor-pointer items-center justify-center transition-opacity duration-[120ms] active:opacity-80 ${focusRing}`}
          >
            <StatusIcon status={status} />
          </button>
          <div className="flex min-w-0 flex-1 flex-col gap-1 px-2 py-3">
            <Link
              href={`/article/?id=${article.id}`}
              className={`line-clamp-2 text-base font-bold [overflow-wrap:anywhere] ${done ? "text-ink-3 line-through" : "text-ink"} ${focusRing}`}
            >
              {article.title}
            </Link>
            <p className="flex flex-wrap items-center gap-x-3 gap-y-1 text-[13px] text-ink-3">
              <span className="font-mono [overflow-wrap:anywhere]">{host(article.url)}</span>
              <span className="inline-flex items-center gap-1">
                <Icon name={contentType(article.url) === "video" ? "video" : "file-text"} size={14} />
                {contentType(article.url) === "video" ? "영상" : "문서"}
              </span>
              <span>{article.category.label}</span>
              {saved && <span>{saved}</span>}
            </p>
          </div>
          <span
            className={`min-w-11 text-right text-[13px] ${status === "IN_PROGRESS" ? "font-bold text-ink" : done ? "text-done-ink" : "text-ink-2"}`}
          >
            {STATUS_LABEL[status]}
          </span>
        </div>
      </div>
    </li>
  );
}
