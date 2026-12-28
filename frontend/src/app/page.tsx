import type { Metadata } from "next";
import { allo } from "@/components/landing/allo";
import { Footer } from "@/components/landing/Footer";
import { Header } from "@/components/landing/Header";
import { Hero } from "@/components/landing/Hero";
import { Scenes } from "@/components/landing/Scenes";

const description = "개발 문서·영상 링크를 저장하고, 읽다 만난 모르는 단어를 복습하는 읽을거리 큐와 단어장";

export const metadata: Metadata = {
  title: "DevQueue: 저장한 콘텐츠를 오늘 볼 순서로",
  description,
  openGraph: { title: "DevQueue", description, type: "website", locale: "ko_KR" },
};

export default function Landing() {
  return (
    <div className={`${allo.variable} min-h-screen bg-land-bg font-sans text-land-ink`}>
      <div className="mx-auto max-w-[1160px] px-6 sm:px-8">
        <Header />
        <main>
          <Hero />
          <Scenes />
          <Footer />
        </main>
      </div>
    </div>
  );
}
