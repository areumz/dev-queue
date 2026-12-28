"use client";

import type { ButtonHTMLAttributes } from "react";

type Variant = "primary" | "secondary" | "danger" | "text";

const base =
  "inline-flex items-center justify-center gap-2 rounded-lg font-bold cursor-pointer transition-[opacity,background-color,color] duration-[120ms] active:opacity-80 disabled:cursor-not-allowed disabled:opacity-50 aria-busy:cursor-progress aria-busy:opacity-60";

const variants: Record<Variant, string> = {
  primary: "h-12 px-5 text-[15px] bg-ink text-bg",
  secondary: "h-11 px-4 text-sm border border-line-input bg-bg text-ink hover:bg-hover",
  danger: "h-11 px-5 text-sm bg-danger text-bg",
  text: "h-11 px-2 text-sm text-ink-2 hover:text-ink",
};

export function Button({
  variant,
  loading,
  onClick,
  className = "",
  type = "button",
  ...rest
}: { variant: Variant; loading?: boolean } & ButtonHTMLAttributes<HTMLButtonElement>) {
  const busy = !!loading;
  return (
    <button
      {...rest}
      type={type}
      aria-busy={busy || undefined}
      aria-disabled={busy || undefined}
      onClick={(e) => {
        if (busy) {
          e.preventDefault();
          return;
        }
        onClick?.(e);
      }}
      className={`${base} ${variants[variant]} ${className}`}
    />
  );
}
