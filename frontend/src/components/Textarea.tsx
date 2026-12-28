"use client";

import type { TextareaHTMLAttributes } from "react";

export function Textarea({ className = "", ...rest }: TextareaHTMLAttributes<HTMLTextAreaElement>) {
  return (
    <textarea
      rows={3}
      {...rest}
      className={`w-full box-border rounded-lg border border-line-input bg-bg text-ink p-4 text-base leading-[1.7] min-h-24 max-h-80 resize-none [field-sizing:content] aria-invalid:border-danger ${className}`}
    />
  );
}
