import {
  ArrowLeft, Check, ChevronDown, CircleAlert, ChevronRight, Circle, CircleDot, ExternalLink, Eye, EyeOff, FileText,
  Link, Loader, LogOut, Plus, Search, Sparkles, Trash2, User, Video, X, type LucideIcon,
} from "lucide-react";

const icons = {
  "arrow-left": ArrowLeft,
  "circle-alert": CircleAlert,
  check: Check,
  "chevron-down": ChevronDown,
  "chevron-right": ChevronRight,
  circle: Circle,
  "circle-dot": CircleDot,
  "external-link": ExternalLink,
  eye: Eye,
  "eye-off": EyeOff,
  "file-text": FileText,
  link: Link,
  loader: Loader,
  "log-out": LogOut,
  plus: Plus,
  search: Search,
  sparkles: Sparkles,
  trash: Trash2,
  user: User,
  video: Video,
  x: X,
} satisfies Record<string, LucideIcon>;

export type IconName = keyof typeof icons;

export function Icon({ name, size = 20, className }: { name: IconName; size?: number; className?: string }) {
  const C = icons[name];
  return <C size={size} className={className} aria-hidden="true" />;
}
