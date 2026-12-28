import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useState } from "react";
import { describe, expect, it, vi } from "vitest";
import { Button } from "./Button";
import { Field } from "./Field";
import { ReadStatusGroup } from "./ReadStatusGroup";
import { Switch } from "./Switch";
import { Textarea } from "./Textarea";
import type { ReadStatus } from "@/lib/types";

describe("form components", () => {
  it("Button loading이면 클릭해도 onClick이 안 불린다", async () => {
    const onClick = vi.fn();
    render(<Button variant="primary" loading onClick={onClick}>저장</Button>);
    const b = screen.getByRole("button", { name: "저장" });
    expect(b).toHaveAttribute("aria-busy", "true");
    await userEvent.click(b);
    expect(onClick).not.toHaveBeenCalled();
  });

  it("loading인 submit Button은 form을 제출하지 않는다", async () => {
    const spy = vi.fn((e: { preventDefault: () => void }) => e.preventDefault());
    const { rerender } = render(
      <form onSubmit={spy}><Button variant="primary" type="submit" loading>저장</Button></form>,
    );
    await userEvent.click(screen.getByRole("button", { name: "저장" }));
    expect(spy).not.toHaveBeenCalled();
    rerender(<form onSubmit={spy}><Button variant="primary" type="submit">저장</Button></form>);
    await userEvent.click(screen.getByRole("button", { name: "저장" }));
    expect(spy).toHaveBeenCalledTimes(1);
  });

  it("Field는 라벨로 입력을 찾을 수 있다", () => {
    render(<Field label="아이디" marker="required"><input /></Field>);
    expect(screen.getByLabelText(/아이디/)).toBeInTheDocument();
    expect(screen.getByText("필수")).toBeInTheDocument();
  });

  it("Field error는 role=alert로 읽힌다", () => {
    render(<Field label="아이디" error="이미 사용 중인 아이디예요."><input /></Field>);
    expect(screen.getByRole("alert")).toHaveTextContent("이미 사용 중인 아이디예요.");
    expect(screen.getByLabelText(/아이디/)).toHaveAttribute("aria-invalid", "true");
  });

  it("Switch는 Space로 토글되고 aria-checked가 바뀐다", async () => {
    function Host() {
      const [on, setOn] = useState(false);
      return <Switch checked={on} onChange={setOn} label="뜻 가리기" />;
    }
    render(<Host />);
    const s = screen.getByRole("switch", { name: "뜻 가리기" });
    expect(s).toHaveAttribute("aria-checked", "false");
    s.focus();
    await userEvent.keyboard(" ");
    expect(s).toHaveAttribute("aria-checked", "true");
  });

  it("ReadStatusGroup은 ArrowRight로 다음 칸을 선택하고 onChange(IN_PROGRESS)를 부른다", async () => {
    const onChange = vi.fn();
    function Host() {
      const [v, setV] = useState<ReadStatus>("WAITING");
      return <ReadStatusGroup value={v} onChange={(n) => { setV(n); onChange(n); }} />;
    }
    render(<Host />);
    expect(screen.getByRole("radiogroup")).toBeInTheDocument();
    expect(screen.getAllByRole("radio")).toHaveLength(3);
    screen.getByRole("radio", { name: "대기" }).focus();
    await userEvent.keyboard("{ArrowRight}");
    expect(onChange).toHaveBeenCalledWith("IN_PROGRESS");
    expect(screen.getByRole("radio", { name: "진행 중" })).toHaveAttribute("aria-checked", "true");
  });

  it("Textarea는 maxLength를 그대로 전달하고 글자 수 문구가 없다", () => {
    const { container } = render(<Textarea maxLength={255} defaultValue="메모" aria-label="메모" />);
    expect(screen.getByLabelText("메모")).toHaveAttribute("maxlength", "255");
    expect(container).not.toHaveTextContent(/\d+\s*\/\s*255/);
  });
});
