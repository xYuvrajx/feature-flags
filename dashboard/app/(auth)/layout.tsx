import type { Viewport } from "next";

// Phone browsers colour their status bar to match the grey top of the page
export const viewport: Viewport = {
  themeColor: [
    { media: "(prefers-color-scheme: light)", color: "#d8d8d4" },
    { media: "(prefers-color-scheme: dark)", color: "#2b2b29" },
  ],
};

export default function AuthLayout({ children }: LayoutProps<"/">) {
  return children;
}
