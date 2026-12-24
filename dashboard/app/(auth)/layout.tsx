import type { Viewport } from "next";
import { SKIP_WHEN_LOGGED_IN } from "@/lib/loggedIn";

// phone status bar matches the grey top of the page
export const viewport: Viewport = {
  themeColor: [
    { media: "(prefers-color-scheme: light)", color: "#d8d8d4" },
    { media: "(prefers-color-scheme: dark)", color: "#2b2b29" },
  ],
};

// a form sent before React is ready would reload the page and empty it
const HOLD_FORM = `addEventListener("submit", (event) => event.preventDefault());`;

export default function AuthLayout({ children }: LayoutProps<"/">) {
  return (
    <>
      <script dangerouslySetInnerHTML={{ __html: SKIP_WHEN_LOGGED_IN + HOLD_FORM }} />
      {children}
    </>
  );
}
