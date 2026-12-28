// 깜빡임 대신 정적 블록(모션 없음).
export function Skeleton({ className = "h-4 w-full" }: { className?: string }) {
  return <div aria-hidden="true" className={`rounded-lg bg-seg ${className}`} />;
}
