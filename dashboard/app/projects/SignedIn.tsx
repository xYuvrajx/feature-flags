"use client";

import { useEffect, useState, type ReactNode } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { api, hasToken, logout, TOKEN_KEY } from "@/lib/api";
import type { User } from "@/lib/types";
import styles from "./SignedIn.module.css";

export default function SignedIn({ children }: { children: ReactNode }) {
  const router = useRouter();
  const [ready, setReady] = useState(false);
  const [user, setUser] = useState<User | null>(null);

  useEffect(() => {
    if (!hasToken()) {
      router.replace("/login");
      return;
    }
    setReady(true);

    api<User>("/me")
      .then(setUser)
      .catch(() => setUser(null));

    // Another tab changed the token this one uses: removed means logged out or expired there, so here too
    const onStorage = (event: StorageEvent) => {
      if (event.key !== TOKEN_KEY) return;
      if (event.newValue === null) window.location.replace("/login?expired");
      else window.location.reload();
    };
    window.addEventListener("storage", onStorage);
    return () => window.removeEventListener("storage", onStorage);
  }, [router]);

  return (
    <>
      <header className={styles.topbar}>
        <Link href="/projects" className="wordmark">
          <span className="toggle-glyph" />
          feature-flags
        </Link>
        {ready && (
          <div className={styles.account}>
            {user && <span className={styles.email}>{user.email}</span>}
            <Link href="/account" className={styles.accountLink}>
              Account
            </Link>
            <button type="button" className="link" onClick={() => logout()}>
              Log out
            </button>
          </div>
        )}
      </header>
      {ready && children}
    </>
  );
}
