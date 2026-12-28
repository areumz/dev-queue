import { describe, expect, it } from "vitest";
import { contentType, counts, filterQueue, host } from "./articleView";
import type { Article, ReadStatus } from "./types";

const a = (id: number, status: ReadStatus, title = `t${id}`, url = `https://site${id}.com/x`): Article => ({
  id,
  title,
  url,
  category: { code: "ETC", label: "기타" },
  memo: "",
  status,
  createdAt: "2026-01-01T00:00:00",
});

describe("contentType", () => {
  it("https://youtu.be/x → video, https://example.com/youtube.com → doc, 'not a url' → doc", () => {
    expect(contentType("https://youtu.be/x")).toBe("video");
    expect(contentType("https://www.youtube.com/watch?v=1")).toBe("video");
    expect(contentType("https://m.youtube.com/watch?v=1")).toBe("video");
    expect(contentType("https://example.com/youtube.com")).toBe("doc");
    expect(contentType("not a url")).toBe("doc");
  });
});

describe("host", () => {
  it("호스트를 돌려주고 실패하면 원문", () => {
    expect(host("https://velog.io/@a/b")).toBe("velog.io");
    expect(host("not a url")).toBe("not a url");
  });
});

describe("filterQueue", () => {
  const list = [a(1, "WAITING"), a(2, "DONE"), a(3, "IN_PROGRESS"), a(4, "WAITING"), a(5, "IN_PROGRESS")];

  it("todo 탭은 IN_PROGRESS가 앞이고 DONE을 뺀다", () => {
    expect(filterQueue(list, "todo", "").map((x) => x.id)).toEqual([3, 5, 1, 4]);
    expect(filterQueue(list, "done", "").map((x) => x.id)).toEqual([2]);
    expect(filterQueue(list, "all", "").map((x) => x.id)).toEqual([1, 2, 3, 4, 5]);
  });

  it("검색은 제목과 호스트를 대소문자 무시로 찾는다", () => {
    const l = [a(1, "WAITING", "React Hooks"), a(2, "WAITING", "other", "https://Velog.io/a")];
    expect(filterQueue(l, "all", "REACT").map((x) => x.id)).toEqual([1]);
    expect(filterQueue(l, "all", "velog").map((x) => x.id)).toEqual([2]);
    expect(filterQueue(l, "all", "  ").length).toBe(2);
  });
});

describe("counts", () => {
  it("탭별 개수", () => {
    expect(counts([a(1, "WAITING"), a(2, "DONE"), a(3, "IN_PROGRESS")])).toEqual({ todo: 2, done: 1, all: 3 });
  });
});
