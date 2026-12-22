import type { Metadata } from "next";
import { Hanken_Grotesk } from "next/font/google";
import "./globals.css";

const sans = Hanken_Grotesk({ subsets: ["latin"], weight: ["400", "500", "600", "700"], variable: "--font-sans" });

export const metadata: Metadata = {
  // Link previews need a full address for their image
  metadataBase: new URL("https://feature-flags-by-yuvraj.vercel.app"),
  title: { default: "Feature flags", template: "%s · Feature flags" },
  description: "Switch features on and off per environment",
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="en" className={sans.variable}>
      <body>{children}</body>
    </html>
  );
}
