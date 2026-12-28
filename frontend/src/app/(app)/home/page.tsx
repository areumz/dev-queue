"use client";

import Link from "next/link";
import { useCallback, useEffect, useRef, useState, type ReactNode } from "react";
import { Button } from "../../../components/Button";
import { EmptyState } from "../../../components/EmptyState";
import { ListRow, NEXT_STATUS } from "../../../components/ListRow";
import { Ring } from "../../../components/Ring";
import { Skeleton } from "../../../components/Skeleton";
import { useToast } from "../../../components/Toast";
import * as endpoints from "../../../lib/endpoints";
import { doneToday, hasActivityToday, nextUp, seoulToday } from "../../../lib/homeView";
import { useSession } from "../../../lib/session";
import type { Article, HomeStats, VocabularyListItem } from "../../../lib/types";

const GOAL = 3;
const focusRing = "focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ink";

type Block<T> = { data: T | null; error: boolean; retry: () => void; set: (f: (d: T) => T) => void };

// 블록마다 따로 불러오고 따로 다시 시도한다. 늦게 온 응답과 언마운트 뒤 응답은 버린다.
function useBlock<T>(load: () => Promise<T>): Block<T> {
  const [data, setData] = useState<T | null>(null);
  const [error, setError] = useState(false);
  const [n, setN] = useState(0);
  const loadRef = useRef(load);
  useEffect(() => {
    loadRef.current = load;
  });
  useEffect(() => {
    let live = true;
    loadRef.current().then(
      (d) => live && setData(d),
      () => live && setError(true),
    );
    return () => {
      live = false;
    };
  }, [n]);
  const retry = useCallback(() => {
    setData(null);
    setError(false);
    setN((v) => v + 1);
  }, []);
  const set = useCallback((f: (d: T) => T) => setData((d) => (d ? f(d) : d)), []);
  return { data, error, retry, set };
}

function BlockState({ error, retry, rows, children }: { error: boolean; retry: () => void; rows: number; children: ReactNode }) {
  if (error)
    return (
      <EmptyState
        title="불러오지 못했어요"
        action={
          <Button variant="secondary" onClick={retry}>
            다시 시도
          </Button>
        }
      />
    );
  return <>{children ?? <Skeletons rows={rows} />}</>;
}

function Skeletons({ rows }: { rows: number }) {
  return (
    <div aria-busy="true" className="flex flex-col gap-3">
      {Array.from({ length: rows }, (_, i) => (
        <Skeleton key={i} className="h-12 w-full" />
      ))}
    </div>
  );
}

function greeting(name: string, empty: boolean, active: boolean, done: number): string {
  const head = name ? `${name}님, ` : "";
  if (empty) return `${head}첫 링크를 저장해 볼까요?`;
  if (!active) return `${head}오늘도 시작해볼까요?`;
  return done > 0 ? `${head}오늘 ${done}개 끝냈어요` : `${head}오늘도 이어가 볼까요?`;
}

export default function HomePage() {
  const toast = useToast();
  const { me } = useSession();
  const stats = useBlock<HomeStats>(endpoints.homeStats);
  const list = useBlock<Article[]>(() => endpoints.articles());
  const words = useBlock<VocabularyListItem[]>(() => endpoints.vocabularies({ memorized: false, sort: "NEWEST" }));
  const busy = useRef(new Set<number>());
  const [today] = useState(() => seoulToday());
  const name = (me?.nickname ?? "").trim() || (me?.username ?? "").trim();

  const cycle = useCallback(
    (a: Article) => {
      if (busy.current.has(a.id)) return;
      busy.current.add(a.id);
      const next = NEXT_STATUS[a.status];
      const put = (status: Article["status"]) => list.set((l) => l.map((x) => (x.id === a.id ? { ...x, status } : x)));
      put(next);
      endpoints
        .setStatus(a.id, next)
        .then(
          // 링과 인사가 바뀌도록 통계를 다시 받는다
          () => endpoints.homeStats().then((d) => stats.set(() => d), () => {}),
          () => {
            put(a.status);
            toast.show("상태를 바꾸지 못했어요. 다시 시도해 주세요.");
          },
        )
        .finally(() => busy.current.delete(a.id));
    },
    [list, stats, toast],
  );

  const s = stats.data;
  const empty = !!s && s.totals.articles === 0;
  const done = s ? doneToday(s, today) : 0;
  const shownDone = Math.min(done, GOAL);

  return (
    <div className="mx-auto flex w-full max-w-[1200px] flex-col gap-8 px-4 pt-10 pb-16 sm:px-8">
      <div className="flex flex-wrap items-center justify-between gap-6">
        {s ? (
          <>
            <h1 className="min-w-0 text-4xl leading-tight font-extrabold [overflow-wrap:anywhere] break-keep">
              {greeting(name, empty, hasActivityToday(s, today), done)}
            </h1>
            {!empty && (
              <div className="flex items-center gap-3.5">
                <Ring done={shownDone} total={GOAL} />
                <span className="text-sm text-ink-2">
                  오늘 목표
                  <br />
                  {GOAL}개 중 {shownDone}개
                </span>
              </div>
            )}
          </>
        ) : (
          <BlockState error={stats.error} retry={stats.retry} rows={1}>
            {null}
          </BlockState>
        )}
      </div>

      <div className="flex flex-wrap items-start gap-6">
        {empty ? (
          <section aria-labelledby="q" className="min-w-0 flex-[2_1_560px] border-t border-line pt-6 pb-3">
            <h2 id="q" className="mb-4 text-lg font-bold">
              내 큐
            </h2>
            <Link
              href="/add/"
              className={`inline-flex h-11 items-center rounded-lg bg-ink px-5 text-sm font-bold text-bg transition-opacity duration-[120ms] active:opacity-80 ${focusRing}`}
            >
              링크 추가
            </Link>
          </section>
        ) : (
          <section aria-labelledby="next" className="min-w-0 flex-[2_1_560px] border-t border-line pt-6 pb-3">
            <div className="mb-2 flex items-center justify-between gap-3">
              <h2 id="next" className="text-lg font-bold">
                다음 차례
              </h2>
              <Link href="/queue/" className={`py-3 text-sm text-ink-2 ${focusRing}`}>
                내 큐 전체 보기
              </Link>
            </div>
            <BlockState error={list.error} retry={list.retry} rows={3}>
              {list.data &&
                (nextUp(list.data, 5).length === 0 ? (
                  <EmptyState title="읽을 콘텐츠를 모두 끝냈어요" />
                ) : (
                  <ul className="m-0 list-none border-b border-line p-0">
                    {nextUp(list.data, 5).map((a) => (
                      <ListRow key={a.id} article={a} onCycleStatus={cycle} />
                    ))}
                  </ul>
                ))}
            </BlockState>
          </section>
        )}

        <section
          aria-labelledby="words"
          className="flex min-w-0 flex-[1_1_320px] flex-col gap-4 border-t border-line py-6 max-[900px]:order-first"
        >
          <h2 id="words" className="text-lg font-bold">
            오늘의 단어
          </h2>
          <BlockState error={words.error} retry={words.retry} rows={3}>
            {words.data &&
              (words.data.length === 0 ? (
                <p className="text-[15px] leading-relaxed break-keep text-ink-2">
                  단어를 저장하면 하루 한 번, 아직 못 외운 단어 3개를 보여 드려요.
                </p>
              ) : (
                <ul className="m-0 flex list-none flex-col gap-4 p-0">
                  {words.data.slice(0, 3).map((w) => (
                    <li key={w.id} className="flex min-w-0 flex-col gap-1">
                      <span className="font-mono text-[22px] font-medium [overflow-wrap:anywhere]">{w.word}</span>
                      <span className="text-[15px] text-ink-2 [overflow-wrap:anywhere]">{w.meaning}</span>
                    </li>
                  ))}
                </ul>
              ))}
          </BlockState>
        </section>
      </div>
    </div>
  );
}
