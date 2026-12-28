import { describe, expect, it } from "vitest";
import { googleErrorMessage } from "./googleErrors";

describe("googleErrorMessage", () => {
  it.each(["email-unverified", "cannot-link", "retry", "email-mismatch", "already-linked", "expired", "too-many"])(
    "%s 는 일반 문구와 다른 고유 문구가 있다",
    (code) => expect(googleErrorMessage(code)).not.toBe(googleErrorMessage("unknown-code")),
  );
  it("알 수 없는 코드는 일반 실패 문구", () => {
    expect(googleErrorMessage("nope")).toBe("Google 로그인에 실패했어요. 다시 시도해 주세요.");
    expect(googleErrorMessage("__proto__")).toBe("Google 로그인에 실패했어요. 다시 시도해 주세요.");
  });
  it("cannot-link 문구", () => expect(googleErrorMessage("cannot-link")).toContain("아이디로 로그인"));
});
