"use client";

export function Switch({
  checked,
  onChange,
  label,
}: {
  checked: boolean;
  onChange: (next: boolean) => void;
  label: string;
}) {
  // button 기본 동작: Space/Enter가 click을 일으켜 토글된다.
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      onClick={() => onChange(!checked)}
      className="inline-flex items-center gap-3 min-h-11 text-sm font-medium text-ink cursor-pointer"
    >
      <span>{label}</span>
      <span
        aria-hidden="true"
        className={`relative block h-6 w-10 rounded-xl transition-colors duration-[150ms] ${checked ? "bg-ink" : "bg-line-input"}`}
      >
        <span
          className={`absolute top-[3px] left-[3px] size-[18px] rounded-full bg-bg shadow-float transition-transform duration-[150ms] ${checked ? "translate-x-4" : ""}`}
        />
      </span>
    </button>
  );
}
