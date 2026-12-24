"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { api, ApiError, hasToken, saveToken } from "@/lib/api";
import type { Project } from "@/lib/types";
import styles from "./DemoButton.module.css";

declare global {
  interface Window {
    demoPressed?: boolean;
  }
}

export default function DemoButton({ className }: { className?: string }) {
  const router = useRouter();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  // on success busy stays on: a second tap would make another account
  async function start() {
    if (busy) return;
    setBusy(true);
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

  // false, not undefined: from here on the button starts the demo itself
  useEffect(() => {
    const pressedEarly = window.demoPressed;
    window.demoPressed = false;
    if (pressedEarly) start();
  }, []);

  return (
    <>
      <button type="button" data-demo className={className} aria-disabled={busy} onClick={start}>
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
