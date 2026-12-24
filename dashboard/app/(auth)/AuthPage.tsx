"use client";

import { useEffect, useRef, useState, type FormEvent } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { api, ApiError, DEMO_EMAIL, hasToken, saveToken, tokenUser } from "@/lib/api";
import { ignoreHeldEnter } from "@/lib/keyboard";
import { NEXT_PAGE } from "@/lib/loggedIn";
import DemoButton from "../DemoButton";
import PasswordInput from "../PasswordInput";
import styles from "./AuthPage.module.css";

type Mode = "login" | "signup";

const exampleFlags = [
  { key: "new-checkout", dev: true, prod: true },
  { key: "dark-mode", dev: true, prod: false },
  { key: "search-v2", dev: false, prod: false },
];

function nextPage() {
  const next = new URLSearchParams(window.location.search).get("next") ?? "";
  return NEXT_PAGE.test(next) ? next : "/projects";
}

export default function AuthPage({ mode }: { mode: Mode }) {
  const router = useRouter();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [notice, setNotice] = useState("");
  const [error, setError] = useState("");
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState(false);
  const [next, setNext] = useState("/projects");
  const form = useRef<HTMLFormElement>(null);
  const isLogin = mode === "login";
  const otherPage = (isLogin ? "/signup" : "/login") + (next === "/projects" ? "" : `?next=${encodeURIComponent(next)}`);

  useEffect(() => {
    const isDemo = tokenUser()?.email.endsWith(DEMO_EMAIL);
    if (hasToken() && (isLogin || !isDemo)) {
      router.replace(isDemo ? "/projects" : nextPage());
      return;
    }
    setNext(nextPage());
    const params = new URLSearchParams(window.location.search);
    if (params.has("unsaved")) setNotice("Your session ended before your last change was saved. Log in and make it again.");
    else if (params.has("expired")) setNotice("Your session has ended. Log in again, or start a new demo.");
  }, [router, isLogin]);

  // the fields can be filled in before React is ready
  useEffect(() => {
    setEmail(form.current?.querySelector<HTMLInputElement>("#email")?.value ?? "");
    setPassword(form.current?.querySelector<HTMLInputElement>("#password")?.value ?? "");
  }, []);

  // on touch screens this would open the keyboard over the page
  useEffect(() => {
    const typing = document.activeElement instanceof HTMLInputElement;
    if (!typing && matchMedia("(pointer: fine)").matches) form.current?.querySelector("input")?.focus();
  }, []);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;
    setBusy(true);

    // on success busy stays on until the next page replaces this one
    try {
      const response = await api<{ token: string }>(isLogin ? "/auth/login" : "/auth/register", { method: "POST", body: { email, password } });
      saveToken(response.token);
      router.replace(nextPage());
    } catch (e) {
      setBusy(false);
      setNotice("");
      if (!(e instanceof ApiError)) throw e;
      const fields = e.status === 409 ? { email: e.message } : e.fieldErrors;
      setFieldErrors(fields);
      setError(Object.keys(fields).length > 0 ? "" : e.message);
      const wrongField = fields.email ? "#email" : fields.password || e.status === 401 ? "#password" : null;
      if (wrongField) form.current?.querySelector<HTMLInputElement>(wrongField)?.focus();
    }
  }

  return (
    <main className={styles.page} data-mode={mode}>
      <section className={styles.brand}>
        <Link href="/" className="wordmark">
          <span className="toggle-glyph" />
          feature-flags
        </Link>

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
        <form ref={form} className={`stack ${styles.form}`} onSubmit={handleSubmit} onKeyDown={ignoreHeldEnter} aria-busy={busy}>
          <div>
            <h1>{isLogin ? "Log in" : "Create an account"}</h1>
            {isLogin ? (
              <p className={styles.hint}>Manage your projects, flags and API keys.</p>
            ) : (
              <p className={styles.hint}>
                Already have one? <Link href={otherPage}>Log in</Link>
              </p>
            )}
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
              onChange={(e) => {
                setEmail(e.target.value);
                setFieldErrors({ ...fieldErrors, email: "" });
              }}
              required
              maxLength={255}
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
              onChange={(e) => {
                setPassword(e.target.value);
                setFieldErrors({ ...fieldErrors, password: "" });
              }}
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
            {isLogin ? (busy ? "Logging in…" : "Log in") : busy ? "Creating…" : "Create account"}
          </button>

          {isLogin && (
            <div className={styles.newHere}>
              <p>New here?</p>
              <Link href={otherPage} className={styles.signup}>
                Create account
              </Link>
              <DemoButton className="secondary" />
            </div>
          )}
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
