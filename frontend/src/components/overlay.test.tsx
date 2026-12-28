import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useState } from "react";
import { describe, expect, it, vi } from "vitest";
import { Dialog } from "./Dialog";
import { FilterTabs } from "./FilterTabs";
import { Ring } from "./Ring";
import { ToastProvider, useToast } from "./Toast";

function DialogHarness() {
  const [open, setOpen] = useState(false);
  return (
    <>
      <button onClick={() => setOpen(true)}>열기</button>
      <Dialog open={open} onClose={() => setOpen(false)} title="삭제할까요?">
        <button>취소</button>
        <button>삭제</button>
      </Dialog>
    </>
  );
}

describe("overlay components", () => {
  it("Dialog는 열면 제목에 포커스가 간다", async () => {
    render(<DialogHarness />);
    await userEvent.click(screen.getByRole("button", { name: "열기" }));
    const dlg = screen.getByRole("dialog");
    expect(dlg).toHaveAttribute("aria-modal", "true");
    expect(screen.getByText("삭제할까요?")).toHaveFocus();
  });

  it("Tab은 Dialog 밖으로 나가지 않는다", async () => {
    render(<DialogHarness />);
    await userEvent.click(screen.getByRole("button", { name: "열기" }));
    const cancel = screen.getByRole("button", { name: "취소" });
    const del = screen.getByRole("button", { name: "삭제" });
    await userEvent.tab();
    expect(cancel).toHaveFocus();
    await userEvent.tab();
    expect(del).toHaveFocus();
    await userEvent.tab();
    expect(cancel).toHaveFocus();
    await userEvent.tab({ shift: true });
    expect(del).toHaveFocus();
  });

  it("Esc로 닫히고 포커스가 연 버튼으로 돌아간다", async () => {
    render(<DialogHarness />);
    const opener = screen.getByRole("button", { name: "열기" });
    await userEvent.click(opener);
    await userEvent.keyboard("{Escape}");
    expect(opener).toHaveFocus();
    await waitFor(() => expect(screen.queryByRole("dialog")).toBeNull());
  });

  it("포커스가 body로 빠져도 Esc로 닫힌다", async () => {
    render(<DialogHarness />);
    await userEvent.click(screen.getByRole("button", { name: "열기" }));
    (document.activeElement as HTMLElement).blur();
    expect(document.body).toHaveFocus();
    await userEvent.keyboard("{Escape}");
    await waitFor(() => expect(screen.queryByRole("dialog")).toBeNull());
  });

  it("닫히는 동안 Dialog는 inert이고 body 스크롤은 열린 동안만 잠긴다", async () => {
    render(<DialogHarness />);
    await userEvent.click(screen.getByRole("button", { name: "열기" }));
    expect(document.body.style.overflow).toBe("hidden");
    await waitFor(() => expect(screen.getByRole("dialog").parentElement).toHaveClass("opacity-100"));
    await userEvent.keyboard("{Escape}");
    expect(document.body.style.overflow).toBe("");
    const dlg = screen.getByRole("dialog", { hidden: true });
    expect(dlg.parentElement).toHaveAttribute("inert");
    expect(dlg.parentElement).toHaveClass("pointer-events-none");
    await waitFor(() => expect(screen.queryByRole("dialog", { hidden: true })).toBeNull());
  });

  it("Toast는 show 전에 이미 있는 role=status 영역에서 알린다", async () => {
    function Trigger() {
      const { show } = useToast();
      return <button onClick={() => show("저장했어요")}>보이기</button>;
    }
    render(<ToastProvider><Trigger /></ToastProvider>);
    const region = screen.getByRole("status");
    expect(region).toBeEmptyDOMElement();
    await userEvent.click(screen.getByRole("button", { name: "보이기" }));
    expect(screen.getByRole("status")).toBe(region);
    expect(region).toHaveTextContent("저장했어요");
  });

  it("Toast 동작 버튼을 누르면 onClick이 불린다", async () => {
    const onClick = vi.fn();
    function Trigger() {
      const { show } = useToast();
      return <button onClick={() => show("지웠어요", { label: "되돌리기", onClick })}>보이기</button>;
    }
    render(<ToastProvider><Trigger /></ToastProvider>);
    await userEvent.click(screen.getByRole("button", { name: "보이기" }));
    expect(screen.getByRole("status")).toHaveTextContent("지웠어요");
    await userEvent.click(screen.getByRole("button", { name: "되돌리기" }));
    expect(onClick).toHaveBeenCalledTimes(1);
  });

  it("Ring은 done이 total을 넘어도 aria-label이 total로 읽힌다", () => {
    render(<Ring done={5} total={3} />);
    expect(screen.getByLabelText("오늘 완료 3개, 목표 3개")).toBeInTheDocument();
  });

  it("Ring은 total=0, NaN에도 NaN 없이 그려진다", () => {
    const { container, rerender } = render(<Ring done={2} total={0} />);
    expect(screen.getByLabelText("오늘 완료 0개, 목표 0개")).toBeInTheDocument();
    rerender(<Ring done={Number.NaN} total={Number.NaN} />);
    expect(screen.getByLabelText("오늘 완료 0개, 목표 0개")).toBeInTheDocument();
    expect(container.innerHTML).not.toContain("NaN");
  });

  it("FilterTabs는 ArrowRight로 다음 탭을 선택한다", async () => {
    const onChange = vi.fn();
    render(
      <FilterTabs
        tabs={[{ key: "a", label: "전체", count: 3 }, { key: "b", label: "안 읽음" }]}
        value="a"
        onChange={onChange}
      />,
    );
    screen.getByRole("tab", { name: /전체/ }).focus();
    await userEvent.keyboard("{ArrowRight}");
    expect(onChange).toHaveBeenCalledWith("b");
  });
});
