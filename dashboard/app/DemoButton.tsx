"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import { api, ApiError, hasToken, saveToken } from "@/lib/api";
import type { Project } from "@/lib/types";
import styles from "./DemoButton.module.css";

// Makes a demo account and opens its one project, where the switches are
export default function DemoButton({ className }: { className?: string }) {
  const router = useRouter();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  // On success busy stays on, so a second tap can't make another account
  async function start() {
    if (busy) return;
    setBusy(true);
    setError("");
    try {
      if (!hasToken()) saveToken((await api<{ token: string }>("/auth/demo", { method: "POST" })).token);
      const projects = await api<Project[]>("/projects");
      router.push(projects.length === 1 ? `/projects/${projects[0].id}` : "/projects");
    } catch (e) {
      setBusy(false);
      if (!(e instanceof ApiError)) throw e;
      setError(e.message);
    }
  }

  return (
    <>
      <button type="button" className={className} aria-disabled={busy} onClick={start}>
        {busy ? "Opening demo…" : "Try the demo"}
      </button>
      {error && (
        <p className={`error ${styles.error}`} role="alert">
          {error}
        </p>
      )}
    </>
  );
}
