import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  output: "export",
  trailingSlash: true,
  images: { unoptimized: true },
  turbopack: { root: __dirname },
  // export 빌드에는 rewrites를 넣지 않는다. 개발 서버에서만 백엔드로 넘긴다.
  ...(process.env.NODE_ENV === "development" && {
    async rewrites() {
      return [
        { source: "/api/:path*", destination: "http://localhost:8080/api/:path*" },
        { source: "/oauth2/:path*", destination: "http://localhost:8080/oauth2/:path*" },
        { source: "/login/oauth2/:path*", destination: "http://localhost:8080/login/oauth2/:path*" },
        { source: "/privacy", destination: "http://localhost:8080/privacy" },
        { source: "/css/:path*", destination: "http://localhost:8080/css/:path*" },
      ];
    },
  }),
};

export default nextConfig;
