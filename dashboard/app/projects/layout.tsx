import type { Metadata } from "next";
import { hasAssistant } from "@/lib/assistant";
import SignedIn from "./SignedIn";

export const metadata: Metadata = {
  title: "Projects",
};

export default function ProjectsLayout({ children }: LayoutProps<"/projects">) {
  return <SignedIn assistant={hasAssistant}>{children}</SignedIn>;
}
