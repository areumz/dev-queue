import type { Article } from "./types";

const VIDEO_HOSTS = new Set(["youtube.com", "www.youtube.com", "m.youtube.com", "youtu.be"]);

export function host(url: string): string {
  try {
    return new URL(url).hostname;
  } catch {
    return url;
  }
}

export function contentType(url: string): "video" | "doc" {
  try {
    return VIDEO_HOSTS.has(new URL(url).hostname) ? "video" : "doc";
  } catch {
    return "doc";
  }
}

export function filterQueue(list: Article[], tab: "todo" | "done" | "all", q: string): Article[] {
  const needle = q.trim().toLowerCase();
  const out = list.filter(
    (a) =>
      (tab === "all" || (tab === "done" ? a.status === "DONE" : a.status !== "DONE")) &&
      (!needle || a.title.toLowerCase().includes(needle) || host(a.url).toLowerCase().includes(needle)),
  );
  // 정렬은 안정적이라 같은 그룹 안에서는 서버 순서가 유지된다
  return tab === "todo" ? out.sort((a, b) => Number(b.status === "IN_PROGRESS") - Number(a.status === "IN_PROGRESS")) : out;
}

export function counts(list: Article[]): { todo: number; done: number; all: number } {
  const done = list.filter((a) => a.status === "DONE").length;
  return { todo: list.length - done, done, all: list.length };
}
