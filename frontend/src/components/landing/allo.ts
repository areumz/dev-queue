import localFont from "next/font/local";

// 랜딩 제목에만 쓴다(OFL-1.1, src/fonts/ALLO-OFL.txt). 랜딩 모듈에서만 불러서 다른 화면에는 preload되지 않는다
export const allo = localFont({
  src: "../../fonts/AlloVariable.woff2",
  variable: "--font-allo",
  weight: "100 900",
  display: "swap",
  fallback: ["system-ui", "sans-serif"],
});
