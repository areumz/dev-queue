import { filterQueue } from "./articleView";
import type { Article, HomeStats } from "./types";

export function seoulToday(now: Date = new Date()): string {
  return new Intl.DateTimeFormat("sv-SE", { timeZone: "Asia/Seoul" }).format(now);
}

const n = (v: unknown): number => (typeof v === "number" && Number.isFinite(v) ? v : 0);
const todayRow = (stats: HomeStats, today: string) => stats.days?.find((d) => d.date === today);

export function doneToday(stats: HomeStats, today: string): number {
  return n(todayRow(stats, today)?.done);
}

export function hasActivityToday(stats: HomeStats, today: string): boolean {
  const d = todayRow(stats, today);
  return !!d && (n(d.saved) > 0 || n(d.done) > 0 || n(d.newWords) > 0);
}

export function nextUp(list: Article[], limit: number): Article[] {
  return filterQueue(list, "todo", "").slice(0, limit);
}
