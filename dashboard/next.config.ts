import type { NextConfig } from "next";

// a trailing slash would make //api/... URLs, which the server rejects
const flagServerUrl = (process.env.FLAG_SERVER_URL ?? "http://localhost:8091").replace(/\/+$/, "");

const nextConfig: NextConfig = {
  async headers() {
    return [
      {
        source: "/:path*",
        headers: [
          { key: "X-Content-Type-Options", value: "nosniff" },
          { key: "X-Frame-Options", value: "DENY" },
          { key: "Referrer-Policy", value: "strict-origin-when-cross-origin" },
        ],
      },
    ];
  },
  async rewrites() {
    return [{ source: "/api/:path*", destination: `${flagServerUrl}/api/:path*` }];
  },
};

export default nextConfig;
