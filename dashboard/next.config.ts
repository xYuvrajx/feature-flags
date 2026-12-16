import type { NextConfig } from "next";

const flagServerUrl = process.env.FLAG_SERVER_URL ?? "http://localhost:8080";

const nextConfig: NextConfig = {
  async rewrites() {
    return [{ source: "/api/:path*", destination: `${flagServerUrl}/api/:path*` }];
  },
};

export default nextConfig;
