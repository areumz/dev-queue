import { describe, expect, it } from "vitest";
import { isHttpUrl } from "./url";

describe("isHttpUrl", () => {
  it("https와 http는 통과", () => {
    expect(isHttpUrl("https://a.com/x?y=1")).toBe(true);
    expect(isHttpUrl("http://a.com")).toBe(true);
  });
  it("javascript:, ftp:는 거절", () => {
    expect(isHttpUrl("javascript:alert(1)")).toBe(false);
    expect(isHttpUrl("ftp://a.com")).toBe(false);
  });
  it("공백과 빈 문자열은 거절", () => {
    expect(isHttpUrl(" https://a.com ")).toBe(false);
    expect(isHttpUrl("https://a .com")).toBe(false);
    expect(isHttpUrl("")).toBe(false);
  });
});
