export function Logo({ size = 24 }: { size?: number }) {
  return (
    <svg width={size} height={size} viewBox="0 0 26 26" fill="none" aria-hidden="true">
      <rect x="2" y="4" width="22" height="4" rx="2" className="fill-land-accent" />
      <rect x="2" y="11" width="16" height="4" rx="2" className="fill-land-white" opacity="0.7" />
      <rect x="2" y="18" width="10" height="4" rx="2" className="fill-land-white" opacity="0.4" />
    </svg>
  );
}
