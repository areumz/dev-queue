import { describe, expect, it } from "vitest";
import { parseId } from "./idParam";

describe("parseId", () => {
  it.each([
    ["12", 12],
    ["0", null],
    ["-1", null],
    ["1.5", null],
    ["abc", null],
    [null, null],
    ["007", 7],
    ["", null],
    ["99999999999999999999", null],
  ])("%s -> %s", (raw, out) => {
    expect(parseId(raw)).toBe(out);
  });
});
