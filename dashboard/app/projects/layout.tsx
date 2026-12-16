"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { api, logout } from "@/lib/api";
import type { User } from "@/lib/types";
import styles from "./layout.module.css";

export default function ProjectsLayout({ children }: LayoutProps<"/projects">) {
  const [user, setUser] = useState<User | null>(null);

  useEffect(() => {
    api<User>("/me")
      .then(setUser)
      .catch(() => setUser(null));
  }, []);

  return (
    <>
      <header className={styles.topbar}>
        <Link href="/projects" className="wordmark">
          <span className="toggle-glyph" />
          feature-flags
        </Link>
        <div className={styles.account}>
          {user && <span className={styles.email}>{user.email}</span>}
          <button type="button" className="link" onClick={logout}>
            Log out
          </button>
        </div>
      </header>
      {children}
    </>
  );
}
