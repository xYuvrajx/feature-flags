"use client";

import { useEffect, useState, type FormEvent } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { api, ApiError, tokenUser } from "@/lib/api";
import { ignoreHeldEnter } from "@/lib/keyboard";
import type { Project } from "@/lib/types";
import styles from "./page.module.css";

// Back lands on a full list, so the browser can restore the scroll position
let lastProjects: { userId?: number; list: Project[] } | null = null;

export default function ProjectsPage() {
  const router = useRouter();
  const [projects, setProjects] = useState(() => (lastProjects && lastProjects.userId === tokenUser()?.id ? lastProjects.list : null));
  const [loadError, setLoadError] = useState("");
  const [name, setName] = useState("");
  const [createError, setCreateError] = useState("");
  const [nameInvalid, setNameInvalid] = useState(false);
  const [busy, setBusy] = useState(false);

  async function load() {
    setLoadError("");
    try {
      const list = await api<Project[]>("/projects");
      lastProjects = { userId: tokenUser()?.id, list };
      setProjects(list);
    } catch (e) {
      if (!(e instanceof ApiError)) throw e;
      setLoadError(e.message);
    }
  }

  useEffect(() => {
    load();
  }, []);

  async function handleCreate(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;

    const trimmed = name.trim();
    if (!trimmed) {
      setCreateError("Enter a project name.");
      setNameInvalid(true);
      return;
    }

    setBusy(true);
    setCreateError("");
    setNameInvalid(false);

    try {
      const project = await api<Project>("/projects", { method: "POST", body: { name: trimmed } });
      lastProjects = null;
      router.push(`/projects/${project.id}`);
    } catch (e) {
      setBusy(false);
      if (!(e instanceof ApiError)) throw e;
      setCreateError(e.fieldErrors.name ?? e.message);
      setNameInvalid(e.status === 400 || e.status === 409);
    }
  }

  return (
    <main>
      <p className="eyebrow">Projects</p>
      <h1>Your projects</h1>
      <p className={styles.intro}>Each project has its own flags, a DEV and a PROD switch for each, and its own API keys.</p>

      <form className={styles.create} onSubmit={handleCreate} onKeyDown={ignoreHeldEnter}>
        <input
          aria-label="New project name"
          placeholder="Name, e.g. Web shop"
          value={name}
          onChange={(e) => {
            setName(e.target.value);
            setCreateError("");
            setNameInvalid(false);
          }}
          maxLength={100}
          required
          aria-invalid={nameInvalid}
          aria-describedby={createError ? "create-error" : undefined}
        />
        {createError && (
          <p id="create-error" className={`error ${styles.createError}`} role="alert">
            {createError}
          </p>
        )}
        <button type="submit" aria-disabled={busy}>
          Create project
        </button>
      </form>

      {loadError && (
        <div className={styles.loadError}>
          <p className="error" role="alert">
            {loadError}
          </p>
          <button type="button" className="secondary" onClick={() => load()}>
            Try again
          </button>
        </div>
      )}
      {projects === null && !loadError && <p className={styles.muted}>Loading…</p>}
      {projects?.length === 0 && <p className={styles.muted}>No projects yet. Create one above to start adding flags.</p>}

      {projects && projects.length > 0 && (
        <ul className={styles.list}>
          {projects.map((project) => (
            <li key={project.id}>
              <Link href={`/projects/${project.id}`} className={styles.row}>
                <span className={styles.name}>{project.name}</span>
                <span className={styles.open} aria-hidden="true">
                  Open →
                </span>
              </Link>
            </li>
          ))}
        </ul>
      )}
    </main>
  );
}
