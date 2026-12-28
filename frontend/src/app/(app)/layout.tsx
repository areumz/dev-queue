"use client";

import type { ReactNode } from "react";
import { AppShell } from "../../components/AppShell";
import { TodayWordsPopup } from "../../components/TodayWordsPopup";
import { ToastProvider } from "../../components/Toast";
import { RequireAuth } from "../../lib/session";

export default function AppLayout({ children }: { children: ReactNode }) {
  return (
    <RequireAuth>
      <ToastProvider>
        <AppShell>{children}</AppShell>
        <TodayWordsPopup />
      </ToastProvider>
    </RequireAuth>
  );
}
