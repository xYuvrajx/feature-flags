import type { Metadata } from "next";
import Link from "next/link";
import styles from "./not-found.module.css";

export const metadata: Metadata = {
  title: "Page not found",
};

export default function NotFound() {
  return (
    <main className={styles.page}>
      <Link href="/" className="wordmark">
        <span className="toggle-glyph" />
        feature-flags
      </Link>
      <div>
        <p className="eyebrow">404</p>
        <h1>Page not found</h1>
        <p className={styles.text}>The address may be mistyped, or the page no longer exists.</p>
      </div>
      <Link href="/projects" className={styles.button}>
        Go to your projects
      </Link>
    </main>
  );
}
