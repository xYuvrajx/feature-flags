import type { Metadata } from "next";
import SignedIn from "./SignedIn";

export const metadata: Metadata = {
  title: "Projects",
};

export default function ProjectsLayout({ children }: LayoutProps<"/projects">) {
  return <SignedIn>{children}</SignedIn>;
}
