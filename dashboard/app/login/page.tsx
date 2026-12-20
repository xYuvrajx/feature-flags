"use client";

import { useEffect, useState, type FormEvent, type MouseEvent } from "react";
import { useRouter } from "next/navigation";
import { api, ApiError, hasToken, saveToken } from "@/lib/api";
import { ignoreHeldEnter } from "@/lib/keyboard";
import PasswordInput from "../PasswordInput";
import styles from "./page.module.css";

type Mode = "login" | "register";

const exampleFlags = [
  { key: "new-checkout", dev: true, prod: true },
  { key: "dark-mode", dev: true, prod: false },
  { key: "search-v2", dev: false, prod: false },
];

// Back to the page that sent you here. Only our own pages, so a crafted link can't send you to another site.
function nextPage() {
  const next = new URLSearchParams(window.location.search).get("next") ?? "";
  return next.startsWith("/projects") || next.startsWith("/account") ? next : "/projects";
}

export default function LoginPage() {
  const router = useRouter();
  const [mode, setMode] = useState<Mode>("login");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [notice, setNotice] = useState("");
  const [error, setError] = useState("");
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState(false);
  const isLogin = mode === "login";

  useEffect(() => {
    if (hasToken()) {
      router.replace(nextPage());
      return;
    }
    const params = new URLSearchParams(window.location.search);
    if (params.has("unsaved")) setNotice("Your session ended before your last change was saved. Log in and make it again.");
    else if (params.has("expired")) setNotice("Your session has ended. Please log in again.");
  }, [router]);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;
    setBusy(true);
    setNotice("");
    setError("");
    setFieldErrors({});

    // On success busy stays on until the next page replaces this one, so a second click can't send it again
    try {
      const response = await api<{ token: string }>(`/auth/${mode}`, { method: "POST", body: { email, password } });
      saveToken(response.token);
      router.replace(nextPage());
    } catch (e) {
      setBusy(false);
      if (!(e instanceof ApiError)) throw e;
      const fields = e.status === 409 ? { email: e.message } : e.fieldErrors;
      setFieldErrors(fields);
      setError(Object.keys(fields).length > 0 ? "" : e.message);
    }
  }

  // The second click of a double-click would switch straight back
  function switchMode(event: MouseEvent) {
    if (busy || event.detail > 1) return;
    setMode(isLogin ? "register" : "login");
    setNotice("");
    setError("");
    setFieldErrors({});
  }

  return (
    <main className={styles.page}>
      <section className={styles.brand}>
        <h1 className="wordmark">
          <span className="toggle-glyph" />
          feature-flags
        </h1>

        <p className={styles.tagline}>Ship it dark. Switch it on when you&apos;re ready.</p>

        <div className={styles.board} aria-hidden="true">
          {exampleFlags.map((flag) => (
            <div key={flag.key} className={styles.row}>
              <span>{flag.key}</span>
              <MiniSwitch label="DEV" on={flag.dev} />
              <MiniSwitch label="PROD" on={flag.prod} />
            </div>
          ))}
        </div>

        <div className={styles.figs}>
          <div>
            <b>&lt; 1 s</b>
            <span>for a switch to reach every connected app</span>
          </div>
          <div>
            <b>0 calls</b>
            <span>over the network when an app checks a flag</span>
          </div>
        </div>
      </section>

      <section className={styles.formSide}>
        <form className={`stack ${styles.form}`} onSubmit={handleSubmit} onKeyDown={ignoreHeldEnter}>
          <div>
            <h2>{isLogin ? "Log in" : "Create an account"}</h2>
            <p className={styles.hint}>
              {isLogin ? "Manage your projects, flags and API keys." : "One account can own as many projects as you need."}
            </p>
            {/* Up here, not under the button: switching to sign-up grows the form, which would move Create account under the pointer */}
            <button type="button" className="link" aria-disabled={busy} onClick={switchMode}>
              {isLogin ? "No account yet? Sign up" : "Already have an account? Log in"}
            </button>
            {notice && (
              <p className={styles.notice} role="status">
                {notice}
              </p>
            )}
          </div>

          <div className="field">
            <label htmlFor="email">Email</label>
            <input
              id="email"
              type="email"
              autoComplete="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              required
              maxLength={255}
              autoFocus
              aria-invalid={!!fieldErrors.email}
              aria-describedby={fieldErrors.email ? "email-error" : undefined}
            />
            {fieldErrors.email && (
              <span id="email-error" className="error" role="alert">
                {fieldErrors.email}
              </span>
            )}
          </div>

          <div className="field">
            <label htmlFor="password">Password</label>
            <PasswordInput
              id="password"
              autoComplete={isLogin ? "current-password" : "new-password"}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              minLength={8}
              required
              aria-invalid={!!fieldErrors.password}
              aria-describedby={fieldErrors.password ? "password-error" : isLogin ? undefined : "password-hint"}
            />
            {fieldErrors.password && (
              <span id="password-error" className="error" role="alert">
                {fieldErrors.password}
              </span>
            )}
            {!isLogin && !fieldErrors.password && (
              <span id="password-hint" className={styles.fieldHint}>
                8 to 72 characters
              </span>
            )}
          </div>

          {error && (
            <p className="error" role="alert">
              {error}
            </p>
          )}

          <button type="submit" aria-disabled={busy}>
            {isLogin ? "Log in" : "Create account"}
          </button>
        </form>
      </section>
    </main>
  );
}

function MiniSwitch({ label, on }: { label: string; on: boolean }) {
  return (
    <span className={styles.env}>
      <span className={on ? `${styles.mini} ${styles.miniOn}` : styles.mini} />
      {label}
    </span>
  );
}
