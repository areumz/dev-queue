import { act, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { seoulToday } from "../lib/popupStore";
import type { PopupWord } from "../lib/types";

const popup = vi.fn();
const confirmPopup = vi.fn();
vi.mock("../lib/endpoints", () => ({ popup: () => popup(), confirmPopup: (ids: number[]) => confirmPopup(ids) }));

let meId: number | undefined = 1;
vi.mock("../lib/session", () => ({ useSession: () => ({ me: meId === undefined ? null : { id: meId } }) }));

import { TodayWordsPopup } from "./TodayWordsPopup";

const w = (id: number, word: string): PopupWord => ({ id, word, meaning: `${word} 뜻`, contextSentence: `Use ${word} here.`, articleId: 1, articleTitle: "t", articleHost: "h.dev" });
const three = [w(1, "alpha"), w(2, "beta"), w(3, "gamma")];

beforeEach(() => {
  meId = 1;
  sessionStorage.clear();
  popup.mockReset();
  confirmPopup.mockReset();
});

async function open(words: PopupWord[]) {
  popup.mockResolvedValue(words);
  render(<TodayWordsPopup />);
  return screen.findByRole("dialog");
}

describe("TodayWordsPopup", () => {
  it("단어 0개면 아무것도 그리지 않는다", async () => {
    popup.mockResolvedValue([]);
    const { container } = render(<TodayWordsPopup />);
    await waitFor(() => expect(popup).toHaveBeenCalled());
    await act(async () => {});
    expect(screen.queryByRole("dialog")).toBeNull();
    expect(container).toBeEmptyDOMElement();
  });

  it("불러오는 동안은 그리지 않고, 실패는 조용히 넘긴다", async () => {
    let reject!: (e: Error) => void;
    popup.mockReturnValue(new Promise((_, r) => (reject = r)));
    render(<TodayWordsPopup />);
    expect(screen.queryByRole("dialog")).toBeNull();
    await act(async () => reject(new Error("401")));
    expect(screen.queryByRole("dialog")).toBeNull();
  });

  it("뜻은 처음에 보이지 않고 뜻 보기를 누른 단어만 보인다", async () => {
    await open(three);
    expect(screen.queryByText("alpha 뜻")).toBeNull();
    await userEvent.click(screen.getByRole("button", { name: "alpha 뜻 보기" }));
    expect(screen.getByText("alpha 뜻")).toBeInTheDocument();
    expect(screen.queryByText("beta 뜻")).toBeNull();
    expect(screen.getByText(/Use beta here/)).toBeInTheDocument();
  });

  it("단어가 1개면 제목이 오늘 외울 단어 1개, 3개면 3개", async () => {
    await open([w(1, "alpha")]);
    expect(screen.getByRole("heading", { name: "오늘 외울 단어 1개" })).toBeInTheDocument();
  });

  it("제목에 포커스가 간다", async () => {
    await open(three);
    expect(screen.getByRole("heading", { name: "오늘 외울 단어 3개" })).toHaveFocus();
  });

  it("체크 없이 확인하면 confirmPopup([])을 부르고 완료 화면 없이 닫는다", async () => {
    confirmPopup.mockResolvedValue(undefined);
    await open(three);
    await userEvent.click(screen.getByRole("button", { name: "확인" }));
    expect(confirmPopup).toHaveBeenCalledWith([]);
    await waitFor(() => expect(screen.queryByRole("dialog")).toBeNull());
    expect(screen.queryByText(/외운 단어로 표시했어요/)).toBeNull();
  });

  it("2개를 체크하고 확인하면 confirmPopup([1,2])와 완료 화면, 오늘 저장을 지운다", async () => {
    confirmPopup.mockResolvedValue(undefined);
    await open(three);
    expect(sessionStorage.length).toBe(1);
    await userEvent.click(screen.getByRole("checkbox", { name: "alpha 외웠어요" }));
    await userEvent.click(screen.getByRole("checkbox", { name: "beta 외웠어요" }));
    await userEvent.click(screen.getByRole("button", { name: "확인" }));
    expect(confirmPopup).toHaveBeenCalledWith([1, 2]);
    expect(await screen.findByText("2개를 외운 단어로 표시했어요")).toBeInTheDocument();
    expect(sessionStorage.length).toBe(0);
    await userEvent.click(screen.getByRole("button", { name: "닫기" }));
    await waitFor(() => expect(screen.queryByRole("dialog")).toBeNull());
  });

  it("X는 confirmPopup을 부르지 않고 저장도 남긴다", async () => {
    await open(three);
    await userEvent.click(screen.getByRole("button", { name: "닫기" }));
    expect(confirmPopup).not.toHaveBeenCalled();
    expect(sessionStorage.length).toBe(1);
    await waitFor(() => expect(screen.queryByRole("dialog")).toBeNull());
  });

  it("X로 닫은 뒤 다시 그려도 다시 열리지 않는다", async () => {
    popup.mockResolvedValue(three);
    const { rerender } = render(<TodayWordsPopup />);
    await userEvent.click(await screen.findByRole("button", { name: "닫기" }));
    rerender(<TodayWordsPopup />);
    await act(async () => {});
    await waitFor(() => expect(screen.queryByRole("dialog")).toBeNull());
  });

  it("확인 요청이 실패하면 닫지 않고 오류 문구, 버튼은 다시 눌린다", async () => {
    confirmPopup.mockRejectedValueOnce(new Error("500")).mockResolvedValueOnce(undefined);
    await open(three);
    await userEvent.click(screen.getByRole("button", { name: "확인" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("저장하지 못했어요");
    expect(screen.getByRole("dialog")).toBeInTheDocument();
    expect(sessionStorage.length).toBe(1);
    await userEvent.click(screen.getByRole("button", { name: "확인" }));
    expect(confirmPopup).toHaveBeenCalledTimes(2);
    await waitFor(() => expect(screen.queryByRole("dialog")).toBeNull());
  });

  it("확인을 연달아 눌러도 요청은 한 번", async () => {
    let resolve!: () => void;
    confirmPopup.mockReturnValue(new Promise<void>((r) => (resolve = r)));
    await open(three);
    const btn = screen.getByRole("button", { name: "확인" });
    act(() => {
      btn.click();
      btn.click();
    });
    expect(confirmPopup).toHaveBeenCalledTimes(1);
    await act(async () => resolve());
  });

  it("사용자가 정해지기 전에는 불러오지 않고, 다른 사용자의 저장은 쓰지 않는다", async () => {
    meId = undefined;
    const { unmount } = render(<TodayWordsPopup />);
    await act(async () => {});
    expect(popup).not.toHaveBeenCalled();
    unmount();
    sessionStorage.setItem(`devqueue.popup.9.${seoulToday()}`, JSON.stringify(three));
    meId = 2;
    await open([w(5, "delta")]);
    expect(screen.getByText("delta")).toBeInTheDocument();
    expect(screen.queryByText("alpha")).toBeNull();
  });

  it("엄격 모드 이중 마운트에도 요청은 한 번이고 팝업은 하나", async () => {
    const { StrictMode } = await import("react");
    popup.mockResolvedValue(three);
    render(
      <StrictMode>
        <TodayWordsPopup />
      </StrictMode>,
    );
    await screen.findByRole("dialog");
    expect(popup).toHaveBeenCalledTimes(1);
    expect(screen.getAllByRole("dialog")).toHaveLength(1);
  });
});
