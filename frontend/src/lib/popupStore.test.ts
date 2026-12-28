import { beforeEach, describe, expect, it, vi } from "vitest";
import { clearToday, loadToday, seoulToday } from "./popupStore";
import type { PopupWord } from "./types";

const w = (id: number): PopupWord => ({ id, word: `w${id}`, meaning: "m", contextSentence: null, articleId: 1, articleTitle: "t", articleHost: "h.dev" });

beforeEach(() => sessionStorage.clear());

describe("loadToday", () => {
  it("저장이 없으면 fetcher를 한 번 부르고 sessionStorage에 넣는다", async () => {
    const f = vi.fn().mockResolvedValue([w(1)]);
    expect(await loadToday(f, "2026-12-27")).toEqual([w(1)]);
    expect(f).toHaveBeenCalledTimes(1);
    expect(JSON.parse(sessionStorage.getItem("devqueue.popup..2026-12-27")!)).toEqual([w(1)]);
  });

  it("저장이 있으면 fetcher를 부르지 않는다", async () => {
    sessionStorage.setItem("devqueue.popup..2026-12-27", JSON.stringify([w(2)]));
    const f = vi.fn();
    expect(await loadToday(f, "2026-12-27")).toEqual([w(2)]);
    expect(f).not.toHaveBeenCalled();
  });

  it("동시에 두 번 불러도 fetcher는 한 번", async () => {
    let resolve!: (v: PopupWord[]) => void;
    const f = vi.fn(() => new Promise<PopupWord[]>((r) => (resolve = r)));
    const a = loadToday(f, "2026-12-27");
    const b = loadToday(f, "2026-12-27");
    resolve([w(3)]);
    expect(await a).toEqual([w(3)]);
    expect(await b).toEqual([w(3)]);
    expect(f).toHaveBeenCalledTimes(1);
  });

  it("다른 날짜 키는 서로 섞이지 않는다", async () => {
    await loadToday(() => Promise.resolve([w(1)]), "2026-12-26");
    expect(await loadToday(() => Promise.resolve([w(2)]), "2026-12-27")).toEqual([w(2)]);
    expect(await loadToday(vi.fn(), "2026-12-26")).toEqual([w(1)]);
  });

  it("실패는 저장하지 않고 다음에 다시 요청한다", async () => {
    const f = vi.fn().mockRejectedValueOnce(new Error("x")).mockResolvedValueOnce([w(4)]);
    await expect(loadToday(f, "2026-12-27")).rejects.toThrow("x");
    expect(await loadToday(f, "2026-12-27")).toEqual([w(4)]);
    expect(f).toHaveBeenCalledTimes(2);
  });

  it("깨진 JSON이나 배열이 아닌 저장값은 무시하고 다시 요청한다", async () => {
    sessionStorage.setItem("devqueue.popup..2026-12-27", "{oops");
    expect(await loadToday(() => Promise.resolve([w(5)]), "2026-12-27")).toEqual([w(5)]);
    sessionStorage.setItem("devqueue.popup..2026-12-27", '{"a":1}');
    expect(await loadToday(() => Promise.resolve([w(6)]), "2026-12-27")).toEqual([w(6)]);
  });

  it("sessionStorage가 막혀 있어도 동작한다", async () => {
    const get = vi.spyOn(Storage.prototype, "getItem").mockImplementation(() => {
      throw new Error("blocked");
    });
    const set = vi.spyOn(Storage.prototype, "setItem").mockImplementation(() => {
      throw new Error("blocked");
    });
    expect(await loadToday(() => Promise.resolve([w(7)]), "2026-12-27")).toEqual([w(7)]);
    expect(() => clearToday("2026-12-27")).not.toThrow();
    get.mockRestore();
    set.mockRestore();
  });
});

describe("사용자 구분", () => {
  it("A의 저장은 B에게 돌려주지 않고, B의 clearToday는 A의 저장을 지우지 않는다", async () => {
    await loadToday(() => Promise.resolve([w(1)]), "2026-12-27", "1");
    const f = vi.fn().mockResolvedValue([w(2)]);
    expect(await loadToday(f, "2026-12-27", "2")).toEqual([w(2)]);
    expect(f).toHaveBeenCalledTimes(1);
    clearToday("2026-12-27", "2");
    expect(await loadToday(vi.fn(), "2026-12-27", "1")).toEqual([w(1)]);
  });

  it("모양이 틀린 원소가 있으면 무시하고 다시 요청한다", async () => {
    sessionStorage.setItem("devqueue.popup.1.2026-12-27", "[null]");
    expect(await loadToday(() => Promise.resolve([w(8)]), "2026-12-27", "1")).toEqual([w(8)]);
  });
});

describe("clearToday", () => {
  it("그날 키만 지운다", async () => {
    await loadToday(() => Promise.resolve([w(1)]), "2026-12-26");
    await loadToday(() => Promise.resolve([w(2)]), "2026-12-27");
    clearToday("2026-12-27");
    expect(sessionStorage.getItem("devqueue.popup..2026-12-27")).toBeNull();
    expect(sessionStorage.getItem("devqueue.popup..2026-12-26")).not.toBeNull();
  });
});

describe("seoulToday", () => {
  it("서울 자정 전후로 날짜가 바뀐다", () => {
    expect(seoulToday(new Date("2026-12-27T14:59:59Z"))).toBe("2026-12-27");
    expect(seoulToday(new Date("2026-12-27T15:00:00Z"))).toBe("2026-12-28");
  });
});
