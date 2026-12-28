import { describe, expect, it } from "vitest";
import { safeNext } from "./safeNext";

describe("safeNext", () => {
  it.each([
    ["/queue/", "/queue/"],
    ["/article/?id=3", "/article/?id=3"],
    ["//evil.com", "/home/"],
    ["https://evil.com", "/home/"],
    ["/\\evil.com", "/home/"],
    ["/login/", "/home/"],
    ["/login/?next=/queue/", "/home/"],
    [null, "/home/"],
    ["/\t/evil.com", "/home/"],
    ["/\n/evil.com", "/home/"],
    ["/\r/evil.com", "/home/"],
    ["/" + "a".repeat(199), "/" + "a".repeat(199)],
    ["/" + "a".repeat(200), "/home/"],
  ])("%s -> %s", (raw, out) => expect(safeNext(raw)).toBe(out));
});
