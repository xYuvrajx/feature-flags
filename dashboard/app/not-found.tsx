import type { Metadata } from "next";
import Link from "next/link";

export const metadata: Metadata = {
  title: "Page not found",
};

export default function NotFound() {
  return (
    <main>
      <p className="eyebrow">404</p>
      <h1>Page not found</h1>
      <p>
        <Link href="/projects" className="crumb">
          <span aria-hidden="true">←&nbsp;</span>Back to projects
        </Link>
      </p>
    </main>
  );
}
