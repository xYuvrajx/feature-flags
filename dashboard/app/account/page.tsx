"use client";

import { useContext, useState, type FormEvent } from "react";
import Link from "next/link";
import { api, ApiError, DEMO_EMAIL } from "@/lib/api";
import { ignoreHeldEnter } from "@/lib/keyboard";
import PasswordInput from "../PasswordInput";
import { UserContext } from "../projects/SignedIn";
import styles from "./page.module.css";

export default function AccountPage() {
  const user = useContext(UserContext);
  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [error, setError] = useState("");
  const [saved, setSaved] = useState(false);
  const [busy, setBusy] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;
    setBusy(true);
    setSaved(false);
    setError("");
    setFieldErrors({});

    try {
      await api<void>("/me/password", { method: "PUT", body: { currentPassword, newPassword } });
      setSaved(true);
      setCurrentPassword("");
      setNewPassword("");
    } catch (e) {
      if (!(e instanceof ApiError)) throw e;
      setFieldErrors(e.fieldErrors);
      setError(Object.keys(e.fieldErrors).length > 0 ? "" : e.message);
    } finally {
      setBusy(false);
    }
  }

  if (user?.email.endsWith(DEMO_EMAIL)) {
    return (
      <main>
        <p className="eyebrow">
          <Link href="/projects" className="crumb">
            Projects
          </Link>{" "}
          / Account
        </p>
        <h1>Account</h1>
        <p className={styles.intro}>This is a demo account, so there is no password to change.</p>
      </main>
    );
  }

  return (
    <main>
      <p className="eyebrow">
        <Link href="/projects" className="crumb">
          Projects
        </Link>{" "}
        / Account
      </p>
      <h1>Account</h1>
      <p className={styles.intro}>
        {user && (
          <>
            Signed in as <b>{user.email}</b>
          </>
        )}
      </p>

      <section className={styles.section}>
        <div>
          <h2>Change password</h2>
          <p className={styles.hint}>Other devices stay logged in until their session ends, at most an hour from their last login.</p>
        </div>

        <form className="stack" onSubmit={handleSubmit} onKeyDown={ignoreHeldEnter}>
          <div className="field">
            <label htmlFor="current-password">Current password</label>
            <PasswordInput
              id="current-password"
              autoComplete="current-password"
              value={currentPassword}
              onChange={(e) => {
                setCurrentPassword(e.target.value);
                setError("");
                setFieldErrors(({ currentPassword: _, ...others }) => others);
              }}
              required
              aria-invalid={!!fieldErrors.currentPassword}
              aria-describedby={fieldErrors.currentPassword ? "current-password-error" : undefined}
            />
            {fieldErrors.currentPassword && (
              <span id="current-password-error" className="error" role="alert">
                {fieldErrors.currentPassword}
              </span>
            )}
          </div>

          <div className="field">
            <label htmlFor="new-password">New password</label>
            <PasswordInput
              id="new-password"
              autoComplete="new-password"
              value={newPassword}
              onChange={(e) => {
                setNewPassword(e.target.value);
                setFieldErrors(({ newPassword: _, ...others }) => others);
              }}
              minLength={8}
              required
              aria-invalid={!!fieldErrors.newPassword}
              aria-describedby={fieldErrors.newPassword ? "new-password-error" : "new-password-hint"}
            />
            {fieldErrors.newPassword ? (
              <span id="new-password-error" className="error" role="alert">
                {fieldErrors.newPassword}
              </span>
            ) : (
              <span id="new-password-hint" className={styles.fieldHint}>
                8 to 72 characters
              </span>
            )}
          </div>

          {error && (
            <p className="error" role="alert">
              {error}
            </p>
          )}
          {saved && (
            <p className="notice" role="status">
              Password changed. Use the new one next time you log in.
            </p>
          )}

          <button type="submit" className={styles.submit} aria-disabled={busy}>
            Change password
          </button>
        </form>
      </section>
    </main>
  );
}
