"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { Suspense, useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Button } from "../../../components/Button";
import { CATS, CategoryPicker } from "../../../components/CategoryPicker";
import { Dialog } from "../../../components/Dialog";
import { EmptyState } from "../../../components/EmptyState";
import { Field, inputClass } from "../../../components/Field";
import { Icon } from "../../../components/Icon";
import { savedLabel } from "../../../components/ListRow";
import { NotFoundScreen } from "../../../components/NotFoundScreen";
import { ReadStatusGroup } from "../../../components/ReadStatusGroup";
import { Skeleton } from "../../../components/Skeleton";
import { Textarea } from "../../../components/Textarea";
import { useToast } from "../../../components/Toast";
import { WordCard } from "../../../components/WordCard";
import { ApiError } from "../../../lib/api";
import { host } from "../../../lib/articleView";
import * as endpoints from "../../../lib/endpoints";
import { parseId } from "../../../lib/idParam";
import { isHttpUrl } from "../../../lib/url";
import type { Article, Category, ReadStatus, Vocabulary } from "../../../lib/types";

const focusRing = "focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ink";
const MAX_CONTEXT = 500;

type Loaded = { id: number; article: Article; words: Vocabulary[] } | { id: number; error: "notfound" | "failed" };

export default function ArticlePage() {
  return (
    <Suspense fallback={null}>
      <ArticleLoader />
    </Suspense>
  );
}

function ArticleLoader() {
  const id = parseId(useSearchParams().get("id"));
  const [loaded, setLoaded] = useState<Loaded | null>(null);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    if (id === null) return;
    let live = true;
    Promise.all([endpoints.article(id), endpoints.articleWords(id)]).then(
      ([a, w]) => live && setLoaded({ id, article: a, words: w }),
      (e) => live && setLoaded({ id, error: e instanceof ApiError && e.status === 404 ? "notfound" : "failed" }),
    );
    return () => {
      live = false;
    };
  }, [id, attempt]);

  if (id === null) return <NotFoundScreen embedded />;
  // id가 바뀌었거나 다시 시도하는 동안은 이전 결과를 쓰지 않는다
  if (!loaded || loaded.id !== id)
    return (
      <div aria-busy="true" className="mx-auto flex w-full max-w-[880px] flex-col gap-6 px-4 pt-8 sm:px-8">
        <Skeleton className="h-10 w-3/4" />
        <Skeleton className="h-5 w-1/2" />
        <Skeleton className="h-12 w-full" />
      </div>
    );
  if ("error" in loaded) {
    if (loaded.error === "notfound") return <NotFoundScreen embedded />;
    return (
      <EmptyState
        title="콘텐츠를 불러오지 못했어요"
        action={
          <Button
            variant="secondary"
            onClick={() => {
              setLoaded(null);
              setAttempt((n) => n + 1);
            }}
          >
            다시 시도
          </Button>
        }
      />
    );
  }
  return <Detail key={`${id}-${attempt}`} article={loaded.article} initialWords={loaded.words} />;
}

type StatusSync = { confirmed: ReadStatus; requested: ReadStatus; pending: number; gen: number; chain: Promise<void> };

function Detail({ article, initialWords }: { article: Article; initialWords: Vocabulary[] }) {
  const toast = useToast();
  const router = useRouter();
  const id = article.id;

  // 읽기 상태: 낙관적 반영 + 직렬 전송(내 큐와 같은 방식)
  const [status, setStatus] = useState<ReadStatus>(article.status);
  const sync = useRef<StatusSync>({ confirmed: article.status, requested: article.status, pending: 0, gen: 0, chain: Promise.resolve() });
  const changeStatus = useCallback(
    (next: ReadStatus) => {
      const row = sync.current;
      if (next === row.requested) return;
      row.requested = next;
      row.pending++;
      const gen = row.gen;
      setStatus(next);
      row.chain = row.chain.then(async () => {
        if (row.gen !== gen) {
          row.pending--;
          return;
        }
        try {
          await endpoints.setStatus(id, next);
          row.confirmed = next;
        } catch {
          row.gen++;
          row.requested = row.confirmed;
          setStatus(row.confirmed);
          toast.show("상태를 바꾸지 못했어요. 다시 시도해 주세요.");
        }
        row.pending--;
        if (row.pending === 0) setStatus(row.requested);
      });
    },
    [id, toast],
  );

  // 메모: blur 때 저장. 값이 확정된 값과 같으면 건너뛰고, 진행 중인 저장 뒤에 줄을 세운다.
  const [memo, setMemoText] = useState(article.memo ?? "");
  const [memoState, setMemoState] = useState<"idle" | "saved" | "error">("idle");
  const memoConfirmed = useRef(article.memo ?? "");
  const memoChain = useRef<Promise<void>>(Promise.resolve());
  const saveMemo = (value: string) => {
    memoChain.current = memoChain.current.then(async () => {
      if (value === memoConfirmed.current) return;
      try {
        await endpoints.setMemo(id, value);
        memoConfirmed.current = value;
        setMemoState("saved");
      } catch {
        setMemoState("error");
      }
    });
  };

  // 단어
  const [words, setWords] = useState(initialWords);
  const [busy, setBusy] = useState<Set<number>>(new Set());
  const mark = (wid: number, on: boolean) =>
    setBusy((s) => {
      const n = new Set(s);
      if (on) n.add(wid);
      else n.delete(wid);
      return n;
    });
  const toggle = async (w: Vocabulary) => {
    mark(w.id, true);
    setWords((l) => l.map((x) => (x.id === w.id ? { ...x, memorized: !w.memorized } : x)));
    try {
      await endpoints.toggleWord(w.id);
    } catch {
      setWords((l) => l.map((x) => (x.id === w.id ? { ...x, memorized: w.memorized } : x)));
      toast.show("암기 표시를 바꾸지 못했어요. 다시 시도해 주세요.");
    }
    mark(w.id, false);
  };
  const remove = async (w: Vocabulary) => {
    mark(w.id, true);
    try {
      await endpoints.deleteWord(w.id);
      setWords((l) => l.filter((x) => x.id !== w.id));
      toast.show(`${w.word}을(를) 삭제했어요.`);
    } catch {
      toast.show("단어를 삭제하지 못했어요. 다시 시도해 주세요.");
    }
    mark(w.id, false);
  };
  // 안 외운 단어가 위로, 같은 그룹 안에서는 서버 순서 유지
  const sorted = useMemo(() => [...words.filter((w) => !w.memorized), ...words.filter((w) => w.memorized)], [words]);

  const [wordText, setWordText] = useState("");
  const [meaning, setMeaning] = useState("");
  const [context, setContext] = useState("");
  const [errors, setErrors] = useState<{ word?: string; meaning?: string; context?: string }>({});
  const [adding, setAdding] = useState(false);
  const submitWord = async (e: React.FormEvent) => {
    e.preventDefault();
    const w = wordText.trim();
    const m = meaning.trim();
    const c = context.trim();
    const next = {
      word: w ? undefined : "단어를 입력해 주세요.",
      meaning: m ? undefined : "뜻을 입력해 주세요.",
      context: c.length > MAX_CONTEXT ? "예문은 500자까지 입력할 수 있어요." : undefined,
    };
    setErrors(next);
    if (next.word || next.meaning || next.context || adding) return;
    setAdding(true);
    try {
      const created = await endpoints.addWord(id, { word: w, meaning: m, contextSentence: c || undefined });
      setWords((l) => [...l, created]);
      setWordText("");
      setMeaning("");
      setContext("");
    } catch {
      toast.show("단어를 추가하지 못했어요. 다시 시도해 주세요.");
    }
    setAdding(false);
  };

  // 콘텐츠 수정
  const [info, setInfo] = useState({ title: article.title, url: article.url, category: article.category.code });
  const [editOpen, setEditOpen] = useState(false);
  const [editTitle, setEditTitle] = useState("");
  const [editUrl, setEditUrl] = useState("");
  const [editCategory, setEditCategory] = useState<Category>(info.category);
  const [editErrors, setEditErrors] = useState<{ title?: string; url?: string }>({});
  const [dupId, setDupId] = useState<number | null>(null);
  const [saving, setSaving] = useState(false);
  const openEdit = () => {
    setEditTitle(info.title);
    setEditUrl(info.url);
    setEditCategory(info.category);
    setEditErrors({});
    setDupId(null);
    setEditOpen(true);
  };
  const submitEdit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (saving) return;
    const t = editTitle.trim();
    const u = editUrl.trim();
    const next = {
      title: t ? undefined : "제목을 입력해 주세요.",
      url: isHttpUrl(u) ? undefined : "http:// 또는 https://로 시작하는 주소를 입력해 주세요.",
    };
    setEditErrors(next);
    setDupId(null);
    if (next.title || next.url) return;
    setSaving(true);
    try {
      await endpoints.updateArticle(id, { title: t, url: u, category: editCategory });
      setInfo({ title: t, url: u, category: editCategory });
      setEditOpen(false);
      toast.show("수정했어요.");
    } catch (err) {
      if (err instanceof ApiError && err.status === 409 && err.articleId !== undefined) setDupId(err.articleId);
      else if (err instanceof ApiError && err.status === 400) setEditErrors({ url: err.message });
      else toast.show("저장하지 못했어요. 잠시 뒤 다시 시도해 주세요.");
    }
    setSaving(false);
  };

  // 콘텐츠 삭제
  const [delOpen, setDelOpen] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const cancelRef = useRef<HTMLButtonElement>(null);
  const confirmDelete = async () => {
    setDeleting(true);
    try {
      await endpoints.deleteArticle(id);
      router.push("/queue/");
    } catch {
      setDeleting(false);
      setDelOpen(false);
      toast.show("삭제하지 못했어요. 다시 시도해 주세요.");
    }
  };

  const saved = savedLabel(article.createdAt);

  return (
    <div className="mx-auto flex w-full max-w-[880px] min-w-0 flex-col gap-7 px-4 pt-4 pb-20 sm:px-8">
      <Link href="/queue/" className={`-ml-1.5 inline-flex min-h-11 items-center gap-1 self-start text-sm text-ink-2 ${focusRing}`}>
        <Icon name="arrow-left" size={18} />내 큐
      </Link>

      <section aria-label="콘텐츠 정보" className="-mt-3 flex min-w-0 flex-col gap-5">
        <div className="flex min-w-0 flex-col gap-2.5">
          <h1 className="m-0 text-[28px] leading-[1.35] font-bold [overflow-wrap:anywhere]">{info.title}</h1>
          <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-sm text-ink-3">
            <span>{CATS.find((c) => c.code === info.category)?.label}</span>
            <span className="font-mono text-[13px] [overflow-wrap:anywhere]">{host(info.url)}</span>
            {saved && <span>{saved}</span>}
          </div>
          <span className="font-mono text-[13px] text-ink-3 [overflow-wrap:anywhere]">{info.url}</span>
        </div>
        <div className="flex flex-wrap items-center gap-4">
          {isHttpUrl(info.url) && (
            <a
              href={info.url}
              target="_blank"
              rel="noopener noreferrer"
              className={`inline-flex h-12 items-center gap-2 rounded-lg bg-ink px-5 text-[15px] font-bold text-bg transition-opacity duration-[120ms] active:opacity-80 ${focusRing}`}
            >
              원문 읽으러 가기
              <Icon name="external-link" size={16} />
            </a>
          )}
          <Button variant="secondary" onClick={openEdit}>
            수정
          </Button>
          <div className="sm:ml-auto">
            <ReadStatusGroup value={status} onChange={changeStatus} />
          </div>
        </div>
      </section>

      <section aria-label="메모" className="flex flex-col gap-3 border-t border-line pt-6">
        <label htmlFor="memo" className="text-lg font-bold">
          메모
        </label>
        <Textarea
          id="memo"
          maxLength={255}
          value={memo}
          onChange={(e) => {
            setMemoText(e.target.value);
            setMemoState("idle");
          }}
          onBlur={(e) => saveMemo(e.target.value)}
        />
        <div className="min-h-5 text-sm">
          {memoState === "saved" && (
            <span role="status" className="text-ink-2">
              저장했어요.
            </span>
          )}
          {memoState === "error" && (
            <span role="alert" className="text-danger-ink">
              메모를 저장하지 못했어요. 다시 시도해 주세요.
            </span>
          )}
        </div>
      </section>

      <section aria-label="이 콘텐츠에서 모은 단어" className="flex min-w-0 flex-col gap-5 border-t border-line pt-6">
        <h2 className="m-0 text-lg font-bold">
          이 콘텐츠에서 모은 단어 <span className="font-mono text-sm font-medium text-ink-3">{words.length}</span>
        </h2>
        <form onSubmit={submitWord} noValidate className="flex flex-col gap-3.5">
          <div className="flex flex-wrap gap-3">
            <div className="min-w-0 flex-[1_1_200px]">
              <Field label="단어" error={errors.word}>
                <input className={`${inputClass} font-mono`} type="text" maxLength={255} placeholder="예: serialization" value={wordText} onChange={(e) => setWordText(e.target.value)} />
              </Field>
            </div>
            <div className="min-w-0 flex-[2_1_280px]">
              <Field label="뜻" error={errors.meaning}>
                <input className={inputClass} type="text" maxLength={255} placeholder="예: 직렬화" value={meaning} onChange={(e) => setMeaning(e.target.value)} />
              </Field>
            </div>
          </div>
          <Field label="예문" marker="optional" error={errors.context}>
            <input className={inputClass} type="text" placeholder="예: Objects must be serialized before they are sent." value={context} onChange={(e) => setContext(e.target.value)} />
          </Field>
          <div className="flex justify-end">
            <Button type="submit" variant="primary" loading={adding} className="h-11">
              단어 추가
            </Button>
          </div>
        </form>

        {words.length === 0 ? (
          <p className="m-0 border-y border-line py-6 text-[15px] text-ink-2">아직 모은 단어가 없어요. 읽다가 모르는 단어를 위에 적어 두세요.</p>
        ) : (
          <ul className="m-0 list-none border-b border-line p-0">
            {sorted.map((w) => (
              <WordCard key={w.id} word={w} busy={busy.has(w.id)} onToggle={toggle} onDelete={remove} />
            ))}
          </ul>
        )}
        <Link href="/vocab/" className={`inline-flex min-h-11 items-center self-start text-sm font-bold underline underline-offset-[3px] ${focusRing}`}>
          단어장에서 모두 보기
        </Link>
      </section>

      <section aria-label="콘텐츠 삭제" className="border-t border-line pt-5">
        <Button variant="danger" onClick={() => setDelOpen(true)}>
          삭제
        </Button>
      </section>

      <Dialog open={editOpen} onClose={() => !saving && setEditOpen(false)} title="콘텐츠 수정">
        <form onSubmit={submitEdit} noValidate className="flex flex-col gap-5">
          <Field label="제목" marker="required" error={editErrors.title}>
            <input className={inputClass} type="text" maxLength={255} autoComplete="off" value={editTitle} onChange={(e) => setEditTitle(e.target.value)} />
          </Field>
          <Field label="주소" marker="required" error={dupId === null ? editErrors.url : undefined}>
            <input className={`${inputClass} font-mono text-sm`} type="url" inputMode="url" maxLength={255} autoComplete="off" value={editUrl} onChange={(e) => setEditUrl(e.target.value)} />
          </Field>
          {dupId !== null && (
            <p role="alert" className="-mt-3 text-sm break-words text-danger-ink">
              이미 저장한 다른 콘텐츠예요.{" "}
              <Link href={`/article/?id=${dupId}`} className="font-bold underline">
                저장한 콘텐츠 보기
              </Link>
            </p>
          )}
          <CategoryPicker value={editCategory} onChange={setEditCategory} />
          <div className="grid grid-cols-2 gap-3">
            <button
              type="button"
              onClick={() => setEditOpen(false)}
              disabled={saving}
              className={`h-12 cursor-pointer rounded-lg border border-line-input bg-bg text-[15px] font-bold text-ink transition-opacity duration-[120ms] active:opacity-80 ${focusRing}`}
            >
              취소
            </button>
            <Button type="submit" variant="primary" loading={saving} className="h-12 text-[15px]">
              저장
            </Button>
          </div>
        </form>
      </Dialog>

      <Dialog open={delOpen} onClose={() => !deleting && setDelOpen(false)} title="이 콘텐츠를 삭제할까요?" initialFocusRef={cancelRef}>
        <div className="flex flex-col gap-6">
          <p className="m-0 text-[15px] leading-[1.6] text-ink-2">이 콘텐츠에서 모은 단어도 함께 지워지고, 되돌릴 수 없어요.</p>
          <div className="grid grid-cols-2 gap-3">
            <button
              ref={cancelRef}
              type="button"
              onClick={() => setDelOpen(false)}
              disabled={deleting}
              className={`h-12 cursor-pointer rounded-lg border border-line-input bg-bg text-[15px] font-bold text-ink transition-opacity duration-[120ms] active:opacity-80 ${focusRing}`}
            >
              취소
            </button>
            <Button variant="danger" loading={deleting} onClick={confirmDelete} className="h-12 text-[15px]">
              삭제
            </Button>
          </div>
        </div>
      </Dialog>
    </div>
  );
}
