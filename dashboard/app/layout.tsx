import type { Metadata } from "next";
import { Hanken_Grotesk } from "next/font/google";
import { Analytics } from "@vercel/analytics/next";
import "./globals.css";

const sans = Hanken_Grotesk({ subsets: ["latin"], weight: ["400", "500", "600", "700"], variable: "--font-sans" });

export const metadata: Metadata = {
  metadataBase: new URL("https://feature-flags-by-yuvraj.vercel.app"),
  title: { default: "Feature flags", template: "%s · Feature flags" },
  description: "Switch features on and off per environment",
  openGraph: { siteName: "Feature flags", type: "website", url: "/" },
};

// a press on "Try the demo" before React is ready, see DemoButton
const KEEP_DEMO_PRESS = `addEventListener("click", ({ target }) => { if (target.closest("[data-demo]")) window.demoPressed ??= true; });`;

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="en" className={sans.variable}>
      <body>
        <script dangerouslySetInnerHTML={{ __html: KEEP_DEMO_PRESS }} />
        {children}
        <Analytics />
      </body>
    </html>
  );
}
