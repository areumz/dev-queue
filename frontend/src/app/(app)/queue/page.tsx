"use client";

import Link from "next/link";
import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { EmptyState } from "../../../components/EmptyState";
import { inputClass } from "../../../components/Field";
import { FilterTabs } from "../../../components/FilterTabs";
import { ListRow, NEXT_STATUS } from "../../../components/ListRow";
import { Skeleton } from "../../../components/Skeleton";
import { useToast } from "../../../components/Toast";
import { Button } from "../../../components/Button";
import { counts, filterQueue } from "../../../lib/articleView";
import * as endpoints from "../../../lib/endpoints";
import type { Article, Category, ReadStatus } from "../../../lib/types";

type Tab = "todo" | "done" | "all";
const CATS: { code: Category | undefined; label: string }[] = [
  { code: undefined, label: "전체" },
  { code: "DEV_DOC", label: "개발문서" },
  { code: "AI", label: "AI" },
  { code: "JOB", label: "채용정보" },
  { code: "ETC", label: "기타" },
];
const FOLD_MS = 150;

type Row = { confirmed: ReadStatus; requested: ReadStatus; pending: number; gen: number; chain: Promise<void> };

export default function QueuePage() {
  const toast = useToast();
  const [items, setItems] = useState<Article[] | null>(null);
  const [error, setError] = useState(false);
  const [category, setCategory] = useState<Category | undefined>();
  const [tab, setTab] = useState<Tab>("todo");
  const [q, setQ] = useState("");
  const [reload, setReload] = useState(0);
  // 접히는 중인 행: id → 접히기 전 상태(정렬 위치를 유지하려고)
  const [folding, setFolding] = useState<Map<number, ReadStatus>>(new Map());
  const rows = useRef(new Map<number, Row>());
  const timers = useRef(new Set<ReturnType<typeof setTimeout>>());

  useEffect(() => {
    const set = timers.current;
    return () => set.forEach(clearTimeout);
  }, []);

  // 링크 추가 화면의 "실행 취소"가 지운 글을 목록에서 뺀다
  useEffect(() => {
    const onDeleted = (e: Event) => {
      const id = (e as CustomEvent<number>).detail;
      rows.current.delete(id);
      setItems((l) => l && l.filter((a) => a.id !== id));
    };
    window.addEventListener("devqueue:article-deleted", onDeleted);
    return () => window.removeEventListener("devqueue:article-deleted", onDeleted);
  }, []);

  useEffect(() => {
    let live = true;
    rows.current.clear();
    endpoints.articles(category).then(
      (l) => live && setItems(l),
      () => live && setError(true),
    );
    return () => {
      live = false;
    };
  }, [category, reload]);

  const refetch = (c: Category | undefined) => {
    setItems(null);
    setError(false);
    setCategory(c);
    setReload((n) => n + 1);
  };

  const setRowStatus = useCallback((id: number, status: ReadStatus) => {
    setItems((l) => l && l.map((a) => (a.id === id ? { ...a, status } : a)));
  }, []);

  const cycle = useCallback(
    (article: Article) => {
      const id = article.id;
      const row =
        rows.current.get(id) ??
        ({ confirmed: article.status, requested: article.status, pending: 0, gen: 0, chain: Promise.resolve() } as Row);
      rows.current.set(id, row);
      const next = NEXT_STATUS[row.requested];
      const before = row.requested;
      row.requested = next;
      row.pending++;
      const gen = row.gen;
      setRowStatus(id, next);
      if (tab === "todo" && next === "DONE") {
        setFolding((m) => new Map(m).set(id, before));
        const t = setTimeout(() => {
          timers.current.delete(t);
          setFolding((m) => {
            const n = new Map(m);
            n.delete(id);
            return n;
          });
        }, FOLD_MS);
        timers.current.add(t);
      }
      // 행별 직렬: 앞 요청이 끝난 뒤에 보낸다
      row.chain = row.chain.then(async () => {
        if (row.gen !== gen) {
          row.pending--;
          return;
        }
        try {
          await endpoints.setStatus(id, next);
          row.confirmed = next;
        } catch {
          // 뒤에 줄 선 요청은 버리고 마지막 확정 상태로 되돌린다
          row.gen++;
          row.requested = row.confirmed;
          setRowStatus(id, row.confirmed);
          toast.show("상태를 바꾸지 못했어요. 다시 시도해 주세요.");
        }
        row.pending--;
        if (row.pending === 0) setRowStatus(id, row.requested);
      });
    },
    [tab, setRowStatus, toast],
  );

  const view = useMemo(() => {
    if (!items) return [];
    // 접히는 중인 행은 접히기 전 상태로 걸러서 자리를 유지한다
    const eff = items.map((a) => (folding.has(a.id) ? { ...a, status: folding.get(a.id)! } : a));
    const byId = new Map(items.map((a) => [a.id, a]));
    return filterQueue(eff, tab, q).map((a) => byId.get(a.id)!);
  }, [items, folding, tab, q]);

  const c = items ? counts(items) : { todo: 0, done: 0, all: 0 };

  return (
    <div className="mx-auto flex w-full max-w-[1200px] flex-col gap-5 px-4 pt-8 pb-16 sm:px-8">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="text-[28px] font-bold">내 큐</h1>
        <input
          type="search"
          aria-label="저장한 콘텐츠 검색"
          placeholder="제목이나 도메인으로 검색"
          value={q}
          onChange={(e) => setQ(e.target.value)}
          className={`${inputClass} w-full sm:w-70`}
        />
      </div>
      <FilterTabs
        tabs={[
          { key: "todo", label: "읽을 것", count: c.todo },
          { key: "done", label: "완료", count: c.done },
          { key: "all", label: "전체", count: c.all },
        ]}
        value={tab}
        onChange={(k) => setTab(k as Tab)}
      />
      <div className="flex flex-wrap gap-1.5" role="group" aria-label="카테고리">
        {CATS.map((k) => {
          const on = k.code === category;
          return (
            <button
              key={k.label}
              type="button"
              aria-pressed={on}
              onClick={() => refetch(k.code)}
              className={`h-9 cursor-pointer rounded-lg border px-3 text-sm transition-colors duration-[120ms] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ink ${on ? "border-ink bg-ink text-bg" : "border-line bg-bg text-ink-2"}`}
            >
              {k.label}
            </button>
          );
        })}
      </div>

      {error ? (
        <EmptyState
          title="목록을 불러오지 못했어요"
          action={
            <Button variant="secondary" onClick={() => refetch(category)}>
              다시 시도
            </Button>
          }
        />
      ) : !items ? (
        <div aria-busy="true" className="flex flex-col gap-3">
          {[0, 1, 2, 3, 4].map((i) => (
            <Skeleton key={i} className="h-16 w-full" />
          ))}
        </div>
      ) : items.length === 0 && !category ? (
        <EmptyState
          title="아직 저장한 콘텐츠가 없어요"
          body="읽고 싶은 링크를 저장해 보세요."
          action={
            <Link
              href="/add/"
              className="inline-flex h-11 items-center rounded-lg bg-ink px-5 text-sm font-bold text-bg transition-opacity duration-[120ms] active:opacity-80 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ink"
            >
              링크 추가
            </Link>
          }
        />
      ) : view.length === 0 ? (
        <EmptyState title="조건에 맞는 콘텐츠가 없어요" body="다른 탭이나 카테고리를 선택해 보세요." />
      ) : (
        <ul className="m-0 list-none overflow-hidden border-b border-line p-0">
          {view.map((a) => (
            <ListRow key={a.id} article={a} onCycleStatus={cycle} folding={folding.has(a.id) && a.status === "DONE"} />
          ))}
        </ul>
      )}
    </div>
  );
}
