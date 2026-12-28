"use client";

import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from "react";

type Action = { label: string; onClick: () => void };
type Item = { id: number; message: string; action?: Action };
type Ctx = { show: (message: string, action?: Action) => void };

const ToastContext = createContext<Ctx>({ show: () => {} });
export const useToast = () => useContext(ToastContext);

export function ToastProvider({ children }: { children: ReactNode }) {
  const [items, setItems] = useState<Item[]>([]);
  const next = useRef(0);
  const timers = useRef(new Set<ReturnType<typeof setTimeout>>());

  const dismiss = useCallback((id: number) => setItems((l) => l.filter((i) => i.id !== id)), []);
  const show = useCallback(
    (message: string, action?: Action) => {
      const id = next.current++;
      setItems((l) => [...l, { id, message, action }]);
      const t = setTimeout(() => {
        timers.current.delete(t);
        dismiss(id);
      }, 5000);
      timers.current.add(t);
    },
    [dismiss],
  );
  const value = useMemo(() => ({ show }), [show]);
  useEffect(() => {
    const set = timers.current;
    return () => set.forEach(clearTimeout);
  }, []);

  return (
    <ToastContext.Provider value={value}>
      {children}
      <div role="status" aria-live="polite" className="pointer-events-none fixed inset-x-0 bottom-6 z-60 flex flex-col items-center gap-2 px-4">
        {items.map((i) => (
          <div
            key={i.id}
            className="toast-in pointer-events-auto flex items-center gap-4 rounded-lg bg-ink px-4 py-3 text-sm text-bg shadow-popup"
          >
            <span>{i.message}</span>
            {i.action && (
              <button
                type="button"
                className="min-h-8 cursor-pointer font-bold text-bg underline"
                onClick={() => {
                  i.action?.onClick();
                  dismiss(i.id);
                }}
              >
                {i.action.label}
              </button>
            )}
          </div>
        ))}
      </div>
    </ToastContext.Provider>
  );
}
