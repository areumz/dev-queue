"use client";

import { ChevronLeft } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useRef, useState, type FormEvent } from "react";
import { Button } from "../../../components/Button";
import { CategoryPicker } from "../../../components/CategoryPicker";
import { Field, inputClass } from "../../../components/Field";
import { Textarea } from "../../../components/Textarea";
import { useToast } from "../../../components/Toast";
import { ApiError } from "../../../lib/api";
import * as endpoints from "../../../lib/endpoints";
import type { Category } from "../../../lib/types";
import { isHttpUrl } from "../../../lib/url";

type Errors = { url?: string; title?: string; category?: string };

export default function AddPage() {
  const toast = useToast();
  const router = useRouter();
  const [url, setUrl] = useState("");
  const [title, setTitle] = useState("");
  const [category, setCategory] = useState<Category | null>(null);
  const [memo, setMemo] = useState("");
  const [errors, setErrors] = useState<Errors>({});
  const [dupId, setDupId] = useState<number | null>(null);
  const [saving, setSaving] = useState(false);
  const busy = useRef(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    if (busy.current) return;
    const u = url.trim();
    const t = title.trim();
    const next: Errors = {};
    if (!isHttpUrl(u)) next.url = "http:// 또는 https://로 시작하는 주소를 입력해 주세요.";
    if (!t) next.title = "제목을 입력해 주세요.";
    if (!category) next.category = "카테고리를 선택해 주세요.";
    setErrors(next);
    setDupId(null);
    if (next.url || next.title || next.category || !category) return;

    busy.current = true;
    setSaving(true);
    try {
      const a = await endpoints.createArticle({ title: t, url: u, category, memo: memo.trim() || undefined });
      toast.show("저장했어요", {
        label: "실행 취소",
        onClick: () =>
          endpoints.deleteArticle(a.id).then(
            () => window.dispatchEvent(new CustomEvent("devqueue:article-deleted", { detail: a.id })),
            () => toast.show("실행 취소하지 못했어요. 내 큐에서 지워 주세요."),
          ),
      });
      router.push("/queue/");
    } catch (err) {
      if (err instanceof ApiError && err.status === 409 && err.articleId !== undefined) {
        setDupId(err.articleId);
      } else if (err instanceof ApiError && err.status === 400) {
        setErrors({ url: err.message });
      } else if (err instanceof ApiError) {
        toast.show(err.message);
      } else {
        toast.show("저장하지 못했어요. 잠시 뒤 다시 시도해 주세요.");
      }
      busy.current = false;
      setSaving(false);
    }
  }

  return (
    <div className="mx-auto flex w-full max-w-[640px] flex-col gap-7 px-4 pt-4 pb-20 sm:px-8">
      <Link href="/queue/" className="-ml-1.5 inline-flex min-h-11 items-center gap-1 self-start text-sm text-ink-2">
        <ChevronLeft size={18} aria-hidden="true" />내 큐
      </Link>
      <h1 className="-mt-3 text-[28px] leading-[1.35] font-bold">링크 추가</h1>
      <form noValidate onSubmit={submit} className="flex flex-col gap-6">
        <Field
          label="주소"
          marker="required"
          error={dupId === null ? errors.url : undefined}
        >
          <input
            type="url"
            inputMode="url"
            maxLength={255}
            autoComplete="off"
            placeholder="https://"
            value={url}
            onChange={(e) => setUrl(e.target.value)}
            className={`${inputClass} font-mono text-sm`}
          />
        </Field>
        {dupId !== null && (
          <p role="alert" className="-mt-4 text-sm break-words text-danger-ink">
            이미 저장한 콘텐츠예요.{" "}
            <Link href={`/article/?id=${dupId}`} className="font-bold underline">
              저장한 콘텐츠 보기
            </Link>
          </p>
        )}
        <Field label="제목" marker="required" error={errors.title}>
          <input
            type="text"
            maxLength={255}
            autoComplete="off"
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            className={inputClass}
          />
        </Field>
        <CategoryPicker value={category} onChange={setCategory} error={errors.category} />
        <Field label="메모" marker="optional">
          <Textarea maxLength={255} value={memo} onChange={(e) => setMemo(e.target.value)} />
        </Field>
        <div className="flex justify-end gap-3 pt-2">
          <Link
            href="/queue/"
            className="inline-flex h-12 min-w-30 items-center justify-center rounded-lg border border-line-input bg-bg px-6 text-[15px] font-bold"
          >
            취소
          </Link>
          <Button variant="primary" type="submit" loading={saving} className="w-40">
            {saving ? "저장 중…" : "저장"}
          </Button>
        </div>
      </form>
    </div>
  );
}
