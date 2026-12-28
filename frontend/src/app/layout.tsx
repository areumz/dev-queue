import type { Metadata } from "next";
import localFont from "next/font/local";
import { SessionProvider } from "../lib/session";
import "../styles/globals.css";

const pretendard = localFont({
  src: "../fonts/PretendardVariable.woff2",
  variable: "--font-pretendard",
  weight: "45 920",
  display: "swap",
});

export const metadata: Metadata = {
  title: "DevQueue",
  description: "개발 문서·영상 링크를 저장하고 단어를 복습하는 읽을거리 큐",
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="ko" className={pretendard.variable}>
      <body>
        <SessionProvider>{children}</SessionProvider>
      </body>
    </html>
  );
}
