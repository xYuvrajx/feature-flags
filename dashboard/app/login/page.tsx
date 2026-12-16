"use client";

import { useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import { api, ApiError, saveToken } from "@/lib/api";
import styles from "./page.module.css";

type Mode = "login" | "register";

const exampleFlags = [
  { key: "new-checkout", dev: true, prod: true },
  { key: "dark-mode", dev: true, prod: false },
  { key: "search-v2", dev: false, prod: false },
];

export default function LoginPage() {
  const router = useRouter();
  const [mode, setMode] = useState<Mode>("login");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState(false);
  const isLogin = mode === "login";

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError("");
    setFieldErrors({});

    try {
      const response = await api<{ token: string }>(`/auth/${mode}`, { method: "POST", body: { email, password } });
      saveToken(response.token);
      router.push("/projects");
    } catch (e) {
      if (!(e instanceof ApiError)) throw e;
      const hasFieldErrors = Object.keys(e.fieldErrors).length > 0;
      setFieldErrors(e.fieldErrors);
      setError(hasFieldErrors ? "" : e.message);
    } finally {
      setBusy(false);
    }
  }

  function switchMode() {
    setMode(isLogin ? "register" : "login");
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
        <form className={`stack ${styles.form}`} onSubmit={handleSubmit}>
          <div>
            <h2>{isLogin ? "Log in" : "Create an account"}</h2>
            <p className={styles.hint}>
              {isLogin ? "Manage your projects, flags and API keys." : "One account can own as many projects as you need."}
            </p>
          </div>

          <label>
            Email
            <input type="email" autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} required autoFocus />
            {fieldErrors.email && <span className="error">{fieldErrors.email}</span>}
          </label>

          <label>
            Password
            <input
              type="password"
              autoComplete={isLogin ? "current-password" : "new-password"}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              required
            />
            {fieldErrors.password && <span className="error">{fieldErrors.password}</span>}
          </label>

          {error && <p className="error">{error}</p>}

          <button type="submit" disabled={busy}>
            {isLogin ? "Log in" : "Create account"}
          </button>

          <button type="button" className="link" onClick={switchMode}>
            {isLogin ? "No account yet? Sign up" : "Already have an account? Log in"}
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
