import type { Metadata } from "next";
import { hasAssistant } from "@/lib/assistant";
import SignedIn from "../projects/SignedIn";

export const metadata: Metadata = {
  title: "Account",
};

export default function AccountLayout({ children }: LayoutProps<"/account">) {
  return <SignedIn assistant={hasAssistant}>{children}</SignedIn>;
}
