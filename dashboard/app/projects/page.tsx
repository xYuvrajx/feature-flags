"use client";

import { useEffect, useState, type FormEvent } from "react";
import Link from "next/link";
import { api, ApiError } from "@/lib/api";
import type { Project } from "@/lib/types";
import styles from "./page.module.css";

export default function ProjectsPage() {
  const [projects, setProjects] = useState<Project[] | null>(null);
  const [loadError, setLoadError] = useState("");
  const [name, setName] = useState("");
  const [createError, setCreateError] = useState("");
  const [busy, setBusy] = useState(false);

  async function load() {
    try {
      const list = await api<Project[]>("/projects");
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
    setBusy(true);
    setCreateError("");

    try {
      await api<Project>("/projects", { method: "POST", body: { name } });
      setName("");
      await load();
    } catch (e) {
      if (!(e instanceof ApiError)) throw e;
      setCreateError(e.fieldErrors.name ?? e.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <main>
      <p className="eyebrow">Projects</p>
      <h1>Your projects</h1>
      <p className={styles.intro}>Each project has its own flags, a DEV and a PROD switch for each, and its own API keys.</p>

      <form className={styles.create} onSubmit={handleCreate}>
        <input
          aria-label="New project name"
          placeholder="New project name, e.g. Web shop"
          value={name}
          onChange={(e) => setName(e.target.value)}
          maxLength={100}
          required
        />
        <button type="submit" disabled={busy}>
          Create project
        </button>
      </form>
      {createError && <p className="error">{createError}</p>}

      {loadError && <p className="error">{loadError}</p>}
      {projects === null && !loadError && <p className={styles.muted}>Loading…</p>}
      {projects?.length === 0 && <p className={styles.muted}>No projects yet. Create one above to start adding flags.</p>}

      {projects && projects.length > 0 && (
        <ul className={styles.list}>
          {projects.map((project) => (
            <li key={project.id}>
              <Link href={`/projects/${project.id}`} className={styles.row}>
                <span className={styles.name}>{project.name}</span>
                <span className={styles.open}>Open →</span>
              </Link>
            </li>
          ))}
        </ul>
      )}
    </main>
  );
}
