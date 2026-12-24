import type { NextConfig } from "next";

// a trailing slash would make //api/... URLs, which the server rejects
const flagServerUrl = (process.env.FLAG_SERVER_URL ?? "http://localhost:8091").replace(/\/+$/, "");

const nextConfig: NextConfig = {
  async rewrites() {
    return [{ source: "/api/:path*", destination: `${flagServerUrl}/api/:path*` }];
  },
};

export default nextConfig;
