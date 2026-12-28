"use client";

import { cloneElement, useId, type ReactElement, type ReactNode } from "react";

export const inputClass =
  "w-full box-border rounded-lg border border-line-input bg-bg text-ink text-[15px] font-normal px-4 h-11 aria-invalid:border-danger";

export function Field({
  label,
  hint,
  error,
  marker,
  children,
}: {
  label: string;
  hint?: ReactNode;
  error?: string;
  marker?: "required" | "optional";
  children: ReactElement<Record<string, unknown>>;
}) {
  const id = useId();
  const msgId = `${id}-msg`;
  const described = [hint ? `${id}-hint` : "", error ? msgId : ""].filter(Boolean).join(" ");
  return (
    <div className="flex flex-col gap-2 text-sm font-medium">
      <label htmlFor={id}>
        {label}
        {marker && (
          <span className={`ml-2 text-[13px] ${marker === "required" ? "text-danger" : "text-info"}`}>
            {marker === "required" ? "필수" : "선택"}
          </span>
        )}
      </label>
      {cloneElement(children, {
        id,
        "aria-invalid": error ? true : undefined,
        "aria-describedby": described || undefined,
      })}
      {hint && (
        <span id={`${id}-hint`} className="text-[13px] font-normal text-info">
          {hint}
        </span>
      )}
      {error && (
        <span id={msgId} role="alert" className="text-[13px] font-normal text-danger-ink">
          {error}
        </span>
      )}
    </div>
  );
}
