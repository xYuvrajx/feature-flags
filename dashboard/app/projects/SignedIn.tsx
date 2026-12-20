"use client";

import { createContext, useEffect, useState, type ReactNode } from "react";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { api, hasToken, logout, TOKEN_KEY } from "@/lib/api";
import type { User } from "@/lib/types";
import styles from "./SignedIn.module.css";

export const UserContext = createContext<User | null>(null);

export default function SignedIn({ children }: { children: ReactNode }) {
  const router = useRouter();
  const pathname = usePathname();
  const [ready, setReady] = useState(false);
  const [user, setUser] = useState<User | null>(null);

  useEffect(() => {
    if (!hasToken()) {
      router.replace(`/login?next=${encodeURIComponent(window.location.pathname)}`);
      return;
    }
    setReady(true);

    api<User>("/me")
      .then(setUser)
      .catch(() => setUser(null));

    // Another tab changed the token this one uses: removed means logged out or expired there, so here too
    const onStorage = (event: StorageEvent) => {
      if (event.key !== TOKEN_KEY) return;
      if (event.newValue === null) window.location.replace(`/login?expired&next=${encodeURIComponent(window.location.pathname)}`);
      else window.location.reload();
    };
    window.addEventListener("storage", onStorage);
    return () => window.removeEventListener("storage", onStorage);
  }, [router]);

  return (
    <UserContext value={user}>
      <header className={styles.topbar}>
        <div className={styles.row}>
          <Link href="/projects" className="wordmark">
            <span className="toggle-glyph" />
            feature-flags
          </Link>
          {ready && (
            <div className={styles.account}>
              {user && (
                <span className={styles.email} title={user.email}>
                  {user.email}
                </span>
              )}
              <Link href="/account" className={styles.navLink} aria-current={pathname === "/account" ? "page" : undefined}>
                Account
              </Link>
              <button type="button" className={`link ${styles.navLink}`} onClick={() => logout()}>
                Log out
              </button>
            </div>
          )}
        </div>
      </header>
      {ready && children}
    </UserContext>
  );
}
