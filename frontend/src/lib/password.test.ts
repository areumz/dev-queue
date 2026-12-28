import { describe, expect, it } from "vitest";
import { passwordError } from "./password";

describe("passwordError", () => {
  it("8자 미만이면 오류", () => expect(passwordError("short")).toBeTruthy());
  it("8자 이상 72바이트 이하면 통과", () => {
    expect(passwordError("Password1!")).toBeUndefined();
    expect(passwordError("가".repeat(24))).toBeUndefined();
  });
  it("72바이트를 넘으면 오류(한글 25자)", () => expect(passwordError("가".repeat(25))).toBeTruthy());
});
