import { describe, expect, it } from "vitest";
import { doneToday, hasActivityToday, nextUp, seoulToday } from "./homeView";
import type { Article, HomeStats, ReadStatus } from "./types";

const stats = (days: HomeStats["days"]): HomeStats => ({ totals: { articles: 1, done: 0, words: 0 }, streakDays: 0, days });
const art = (id: number, status: ReadStatus): Article => ({
  id,
  title: `t${id}`,
  url: `https://s${id}.com`,
  category: { code: "ETC", label: "기타" },
  memo: "",
  status,
  createdAt: "2026-01-01T00:00:00",
});

describe("homeView", () => {
  it("seoulToday: 2026-12-26T15:30:00Z → 2026-12-27(서울 00:30)", () => {
    expect(seoulToday(new Date("2026-12-26T15:30:00Z"))).toBe("2026-12-27");
  });
  it("seoulToday: 2026-12-26T14:59:59Z → 2026-12-26", () => {
    expect(seoulToday(new Date("2026-12-26T14:59:59Z"))).toBe("2026-12-26");
  });
  it("doneToday: days에 오늘이 없으면 0", () => {
    expect(doneToday(stats([{ date: "2026-12-26", saved: 1, done: 2, newWords: 0 }]), "2026-12-27")).toBe(0);
    expect(doneToday(stats([]), "2026-12-27")).toBe(0);
  });
  it("doneToday: 오늘 done이 5여도 값을 그대로 돌려준다", () => {
    expect(doneToday(stats([{ date: "2026-12-27", saved: 0, done: 5, newWords: 0 }]), "2026-12-27")).toBe(5);
  });
  it("doneToday: 값이 null·undefined인 옛 데이터는 0", () => {
    const d = [{ date: "2026-12-27", saved: null, done: null, newWords: undefined }] as unknown as HomeStats["days"];
    expect(doneToday(stats(d), "2026-12-27")).toBe(0);
    expect(hasActivityToday(stats(d), "2026-12-27")).toBe(false);
  });
  it("hasActivityToday: 모두 0이면 false, 하나라도 있으면 true", () => {
    expect(hasActivityToday(stats([{ date: "d", saved: 0, done: 0, newWords: 0 }]), "d")).toBe(false);
    expect(hasActivityToday(stats([]), "d")).toBe(false);
    expect(hasActivityToday(stats([{ date: "d", saved: 0, done: 0, newWords: 1 }]), "d")).toBe(true);
    expect(hasActivityToday(stats([{ date: "d", saved: 1, done: 0, newWords: 0 }]), "d")).toBe(true);
  });
  it("nextUp: 진행 중이 앞이고 limit을 넘지 않는다", () => {
    const out = nextUp([art(1, "WAITING"), art(2, "DONE"), art(3, "IN_PROGRESS"), art(4, "WAITING"), art(5, "WAITING")], 3);
    expect(out.map((a) => a.id)).toEqual([3, 1, 4]);
  });
});
