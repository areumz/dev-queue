import { seoulToday } from "./homeView";
import type { PopupWord } from "./types";

// 같은 탭에서 사용자가 바뀌어도 단어가 섞이지 않게 사용자 키를 넣는다
const key = (today: string, user: string) => `devqueue.popup.${user}.${today}`;
const valid = (x: unknown): x is PopupWord =>
  !!x && typeof x === "object" && typeof (x as PopupWord).id === "number" && typeof (x as PopupWord).word === "string" && typeof (x as PopupWord).meaning === "string";
const inflight = new Map<string, Promise<PopupWord[]>>();

export { seoulToday };

function read(today: string, user: string): PopupWord[] | null {
  try {
    const raw = sessionStorage.getItem(key(today, user));
    const v: unknown = raw ? JSON.parse(raw) : null;
    return Array.isArray(v) && v.every(valid) ? v : null;
  } catch {
    return null; // 막혔거나 깨진 저장값은 없는 것으로 본다
  }
}

// 서버는 확인(POST)을 받아야만 그날 팝업을 소진한다. 새로고침·이중 마운트에도 같은 단어를 보이려고 날짜별로 저장한다.
export function loadToday(fetcher: () => Promise<PopupWord[]>, today: string, user = ""): Promise<PopupWord[]> {
  const stored = read(today, user);
  if (stored) return Promise.resolve(stored);
  let p = inflight.get(key(today, user));
  if (!p) {
    p = fetcher()
      .then((words) => {
        try {
          sessionStorage.setItem(key(today, user), JSON.stringify(words));
        } catch {
          // 저장이 막혀도 이번 화면에는 보인다
        }
        return words;
      })
      .finally(() => inflight.delete(key(today, user))); // 실패는 남기지 않아 다음에 다시 시도한다
    inflight.set(key(today, user), p);
  }
  return p;
}

export function clearToday(today: string, user = ""): void {
  try {
    sessionStorage.removeItem(key(today, user));
  } catch {
    // 막혀 있으면 지울 것도 없다
  }
}
