"use client";

import { useState, type FormEvent } from "react";
import Link from "next/link";
import { api, ApiError } from "@/lib/api";
import { ignoreHeldEnter } from "@/lib/keyboard";
import PasswordInput from "../PasswordInput";
import styles from "./page.module.css";

export default function AccountPage() {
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

  return (
    <main>
      <p className="eyebrow">
        <Link href="/projects" className="crumb">
          Projects
        </Link>{" "}
        / Account
      </p>
      <h1>Change password</h1>
      <p className={styles.intro}>Other devices stay logged in until their session ends, at most an hour from their last login.</p>

      <form className={`stack ${styles.form}`} onSubmit={handleSubmit} onKeyDown={ignoreHeldEnter}>
        <label>
          Current password
          <PasswordInput
            autoComplete="current-password"
            value={currentPassword}
            onChange={(e) => setCurrentPassword(e.target.value)}
            required
            aria-invalid={!!fieldErrors.currentPassword}
          />
          {fieldErrors.currentPassword && (
            <span className="error" role="alert">
              {fieldErrors.currentPassword}
            </span>
          )}
        </label>

        <label>
          New password
          <PasswordInput
            autoComplete="new-password"
            value={newPassword}
            onChange={(e) => setNewPassword(e.target.value)}
            minLength={8}
            required
            aria-invalid={!!fieldErrors.newPassword}
          />
          {fieldErrors.newPassword ? (
            <span className="error" role="alert">
              {fieldErrors.newPassword}
            </span>
          ) : (
            <span className={styles.fieldHint}>8 to 72 characters</span>
          )}
        </label>

        {error && (
          <p className="error" role="alert">
            {error}
          </p>
        )}
        {saved && (
          <p className={styles.notice} role="status">
            Password changed. Use the new one next time you log in.
          </p>
        )}

        <button type="submit" aria-disabled={busy}>
          Change password
        </button>
      </form>
    </main>
  );
}
