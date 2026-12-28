"use client";

import { useEffect, useRef, useState } from "react";
import { Button } from "../../../components/Button";
import { EmptyState } from "../../../components/EmptyState";
import { inputClass } from "../../../components/Field";
import { FilterTabs } from "../../../components/FilterTabs";
import { Skeleton } from "../../../components/Skeleton";
import { Switch } from "../../../components/Switch";
import { useToast } from "../../../components/Toast";
import { WordCard } from "../../../components/WordCard";
import * as endpoints from "../../../lib/endpoints";
import type { VocabularyListItem } from "../../../lib/types";

type Sort = "NEWEST" | "OLDEST" | "ALPHA";
const KEY = "devqueue.hideMeaning";
const DEBOUNCE_MS = 300;

export default function VocabPage() {
  const toast = useToast();
  const [items, setItems] = useState<VocabularyListItem[] | null>(null);
  const [error, setError] = useState(false);
  const [memorized, setMemorized] = useState(false);
  const [sort, setSort] = useState<Sort>("NEWEST");
  const [input, setInput] = useState("");
  const [q, setQ] = useState("");
  const [reload, setReload] = useState(0);
  const [hide, setHide] = useState(false);
  const [ready, setReady] = useState(false);
  const [revealed, setRevealed] = useState<Set<number>>(new Set());
  const [busy, setBusy] = useState<Set<number>>(new Set());
  // 서버 확정 전 토글 중인 단어(화면에서는 뒤집혀 보임)
  const [flipped, setFlipped] = useState<Set<number>>(new Set());
  const pending = useRef(new Set<number>());

  // localStorage는 정적 export 사전 렌더에 없으므로 effect 안에서만 쓴다
  useEffect(() => {
    try {
      // 마운트 후 localStorage값 읽기 위한 예외
      // eslint-disable-next-line react-hooks/set-state-in-effect
      setHide(localStorage.getItem(KEY) === "true");
    } catch {
      // 저장소가 막혀 있으면 기본값(꺼짐)
    }
    setReady(true);
  }, []);
  useEffect(() => {
    if (!ready) return;
    try {
      localStorage.setItem(KEY, String(hide));
    } catch {
      // 저장 못 해도 이번 화면에서는 동작한다
    }
  }, [hide, ready]);

  useEffect(() => {
    const t = setTimeout(() => setQ(input.trim()), DEBOUNCE_MS);
    return () => clearTimeout(t);
  }, [input]);

  // 탭·정렬·검색어가 바뀌면 이전 요청의 응답은 버린다
  useEffect(() => {
    let live = true;
    endpoints.vocabularies({ memorized, q, sort }).then(
      (l) => live && (setItems(l.filter((w) => !pending.current.has(w.id))), setError(false)),
      () => live && setError(true),
    );
    return () => {
      live = false;
    };
  }, [memorized, q, sort, reload]);

  const reset = () => {
    setItems(null);
    setError(false);
  };
  const mark = (set: React.Dispatch<React.SetStateAction<Set<number>>>, id: number, on: boolean) =>
    set((s) => {
      const n = new Set(s);
      if (on) n.add(id);
      else n.delete(id);
      return n;
    });

  const toggle = async (w: VocabularyListItem) => {
    if (pending.current.has(w.id)) return;
    pending.current.add(w.id);
    mark(setBusy, w.id, true);
    mark(setFlipped, w.id, true);
    try {
      await endpoints.toggleWord(w.id);
      // 성공하면 다른 탭으로 넘어간 단어이므로 현재 목록에서 뺀다
      setItems((l) => l && l.filter((x) => x.id !== w.id));
    } catch {
      toast.show("암기 표시를 바꾸지 못했어요. 다시 시도해 주세요.");
    }
    pending.current.delete(w.id);
    // 성공·실패 모두 다시 받음: 낡은 응답은 버려짐
    setReload((n) => n + 1);
    mark(setFlipped, w.id, false);
    mark(setBusy, w.id, false);
  };
  const remove = async (w: VocabularyListItem) => {
    if (pending.current.has(w.id)) return;
    pending.current.add(w.id);
    mark(setBusy, w.id, true);
    try {
      await endpoints.deleteWord(w.id);
      setItems((l) => l && l.filter((x) => x.id !== w.id));
      toast.show(`${w.word}을(를) 삭제했어요.`);
    } catch {
      toast.show("단어를 삭제하지 못했어요. 다시 시도해 주세요.");
    }
    pending.current.delete(w.id);
    setReload((n) => n + 1);
    mark(setBusy, w.id, false);
  };

  return (
    <div className="mx-auto flex w-full max-w-[880px] flex-col gap-5 px-4 pt-8 pb-16 sm:px-8">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="text-[28px] font-bold">단어장</h1>
        <input
          type="search"
          aria-label="단어 검색"
          placeholder="단어나 뜻으로 검색"
          value={input}
          onChange={(e) => setInput(e.target.value)}
          className={`${inputClass} w-full sm:w-65`}
        />
      </div>
      <div className="flex flex-wrap items-end justify-between gap-x-3">
        <div className="min-w-0 flex-1">
          <FilterTabs
            tabs={[
              { key: "false", label: "암기중" },
              { key: "true", label: "암기 완료" },
            ]}
            value={String(memorized)}
            onChange={(k) => {
              reset();
              setMemorized(k === "true");
            }}
          />
        </div>
        <div className="flex flex-wrap items-center gap-x-4">
          <select
            aria-label="정렬"
            value={sort}
            onChange={(e) => {
              reset();
              setSort(e.target.value as Sort);
            }}
            className="h-11 cursor-pointer rounded-lg border border-line-input bg-bg px-3 text-sm text-ink"
          >
            <option value="NEWEST">최신순</option>
            <option value="OLDEST">오래된순</option>
            <option value="ALPHA">알파벳순</option>
          </select>
          <Switch
            label="뜻 가리기"
            checked={hide}
            onChange={(v) => {
              setHide(v);
              setRevealed(new Set());
            }}
          />
        </div>
      </div>

      {error ? (
        <EmptyState
          title="단어를 불러오지 못했어요"
          action={
            <Button
              variant="secondary"
              onClick={() => {
                reset();
                setReload((n) => n + 1);
              }}
            >
              다시 시도
            </Button>
          }
        />
      ) : !items ? (
        <div aria-busy="true" className="flex flex-col gap-3">
          {[0, 1, 2, 3].map((i) => (
            <Skeleton key={i} className="h-16 w-full" />
          ))}
        </div>
      ) : items.length === 0 ? (
        q ? (
          <EmptyState title="검색 결과가 없어요" body="다른 단어나 뜻으로 검색해 보세요." />
        ) : (
          memorized ? (
            <EmptyState title="아직 외운 단어가 없어요" body="암기중 탭에서 외운 단어를 체크해 보세요." />
          ) : (
            <EmptyState title="암기중인 단어가 없어요" body="콘텐츠 상세에서 단어를 추가해 보세요." />
          )
        )
      ) : (
        <ul className="m-0 list-none border-b border-line p-0">
          {items.map((w) => (
            <WordCard
              key={w.id}
              word={flipped.has(w.id) ? { ...w, memorized: !w.memorized } : w}
              busy={busy.has(w.id)}
              onToggle={() => toggle(w)}
              onDelete={() => remove(w)}
              meaningHidden={!ready || (hide && !revealed.has(w.id))}
              onReveal={() => setRevealed((s) => new Set(s).add(w.id))}
              source={{ id: w.articleId, title: w.articleTitle }}
            />
          ))}
        </ul>
      )}
    </div>
  );
}
