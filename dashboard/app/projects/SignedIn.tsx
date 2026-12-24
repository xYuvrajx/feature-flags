"use client";

import { createContext, useEffect, useState, type MouseEvent, type ReactNode } from "react";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { api, DEMO_EMAIL, hasToken, logout, TOKEN_KEY, tokenUser } from "@/lib/api";
import type { User } from "@/lib/types";
import AskAssistant from "../AskAssistant";
import styles from "./SignedIn.module.css";

export const UserContext = createContext<User | null>(null);

export default function SignedIn({ assistant, children }: { assistant: boolean; children: ReactNode }) {
  const router = useRouter();
  const pathname = usePathname();
  const [ready, setReady] = useState(false);
  const [user, setUser] = useState<User | null>(null);
  const isDemo = user?.email.endsWith(DEMO_EMAIL) ?? false;

  useEffect(() => {
    if (!hasToken()) {
      const { pathname: page } = window.location;
      router.replace(page === "/projects" ? "/login" : `/login?next=${encodeURIComponent(page)}`);
      return;
    }
    setReady(true);
    const signedIn = tokenUser();
    setUser(signedIn);

    // the session check: a 401 logs out, any other failure keeps the token's user
    api<User>("/me")
      .then(setUser)
      .catch(() => {});

    // another tab changed the token: removed means logged out or expired there
    const onStorage = (event: StorageEvent) => {
      if (event.key !== TOKEN_KEY) return;
      if (event.newValue === null) window.location.replace(`/login?expired&next=${encodeURIComponent(window.location.pathname)}`);
      else if (tokenUser()?.id !== signedIn?.id) window.location.reload();
    };
    window.addEventListener("storage", onStorage);
    return () => window.removeEventListener("storage", onStorage);
  }, [router]);

  return (
    <UserContext value={user}>
      <header className={styles.topbar}>
        {isDemo && (
          <p className={styles.demo}>
            <span>Demo account: change anything you like</span>
            <a href="/signup" onClick={signUp}>
              Create your own account
            </a>
          </p>
        )}
        <div className={styles.row}>
          <Link href="/projects" className="wordmark">
            <span className="toggle-glyph" />
            <span className={styles.name}>feature-flags</span>
          </Link>
          {ready && (
            <div className={styles.account}>
              {user && !isDemo && (
                <>
                  <span className={styles.email} title={user.email}>
                    {user.email}
                  </span>
                  <Link href="/account" className={styles.navLink} aria-current={pathname === "/account" ? "page" : undefined}>
                    Account
                  </Link>
                </>
              )}
              {assistant && <AskAssistant className={`link ${styles.navLink}`}>Ask AI</AskAssistant>}
              {/* a demo account can't be logged in to again */}
              <button
                type="button"
                className={`link ${styles.navLink}`}
                data-logout
                onClick={(event) => {
                  // the project page cancels the click to keep unsaved rules
                  if (!event.defaultPrevented) logout(isDemo ? "/" : "/login");
                }}
              >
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

// /signup sends logged-in people to their projects
function signUp(event: MouseEvent<HTMLAnchorElement>) {
  // the project page cancels the click to keep unsaved rules
  if (event.defaultPrevented) return;
  event.preventDefault();
  logout("/signup");
}
