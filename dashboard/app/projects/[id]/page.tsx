"use client";

import { Fragment, useEffect, useState, type FormEvent } from "react";
import Link from "next/link";
import { useParams } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import { ENVIRONMENTS, type Environment, type Flag, type Project } from "@/lib/types";
import ApiKeys from "./ApiKeys";
import RulesEditor from "./RulesEditor";
import styles from "./page.module.css";

export default function ProjectPage() {
  const { id } = useParams<{ id: string }>();
  const [project, setProject] = useState<Project | null>(null);
  const [flags, setFlags] = useState<Flag[] | null>(null);
  const [loadError, setLoadError] = useState("");

  const [key, setKey] = useState("");
  const [description, setDescription] = useState("");
  const [createError, setCreateError] = useState("");
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [creating, setCreating] = useState(false);

  const [saving, setSaving] = useState("");
  const [switchError, setSwitchError] = useState("");
  const [editing, setEditing] = useState<{ flagId: number; environment: Environment } | null>(null);

  async function loadFlags() {
    const list = await api<Flag[]>(`/projects/${id}/flags`);
    setFlags(list);
  }

  useEffect(() => {
    async function load() {
      try {
        const found = await api<Project>(`/projects/${id}`);
        setProject(found);
        await loadFlags();
      } catch (e) {
        if (!(e instanceof ApiError)) throw e;
        setLoadError(e.message);
      }
    }

    load();
  }, [id]);

  async function handleCreate(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setCreating(true);
    setCreateError("");
    setFieldErrors({});

    try {
      await api<Flag>(`/projects/${id}/flags`, { method: "POST", body: { key, description: description || null } });
      setKey("");
      setDescription("");
      await loadFlags();
    } catch (e) {
      if (!(e instanceof ApiError)) throw e;
      const hasFieldErrors = Object.keys(e.fieldErrors).length > 0;
      setFieldErrors(e.fieldErrors);
      setCreateError(hasFieldErrors ? "" : e.message);
    } finally {
      setCreating(false);
    }
  }

  async function setEnabled(flag: Flag, environment: Environment, enabled: boolean) {
    setSaving(`${flag.id}:${environment}`);
    setSwitchError("");

    try {
      const updated = await api<Flag>(`/projects/${id}/flags/${flag.id}/environments/${environment}`, {
        method: "PUT",
        body: { enabled },
      });
      replaceFlag(updated);
    } catch (e) {
      if (!(e instanceof ApiError)) throw e;
      setSwitchError(`${flag.key} (${environment}): ${e.message}`);
    } finally {
      setSaving("");
    }
  }

  function replaceFlag(updated: Flag) {
    setFlags((current) => (current ?? []).map((f) => (f.id === updated.id ? updated : f)));
  }

  if (loadError) {
    return (
      <main>
        <p className="error">{loadError}</p>
        <Link href="/projects">← Back to projects</Link>
      </main>
    );
  }

  return (
    <main>
      <p className="eyebrow">
        <Link href="/projects" className={styles.crumb}>
          Projects
        </Link>{" "}
        / {project?.name}
      </p>
      <h1>{project?.name ?? "Loading…"}</h1>
      <p className={styles.intro}>Switch a flag here and every app using this project&apos;s API key sees it within a second.</p>

      <form className={styles.create} onSubmit={handleCreate}>
        <label className={styles.keyField}>
          Key
          <input
            className="mono"
            placeholder="new-checkout"
            value={key}
            onChange={(e) => setKey(e.target.value)}
            maxLength={100}
            spellCheck={false}
            autoCapitalize="off"
            required
          />
        </label>
        <label className={styles.descriptionField}>
          Description
          <input
            placeholder="What it turns on (optional)"
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            maxLength={255}
          />
        </label>
        <button type="submit" disabled={creating}>
          Add flag
        </button>
      </form>
      {fieldErrors.key && <p className="error">Key: {fieldErrors.key}</p>}
      {fieldErrors.description && <p className="error">Description: {fieldErrors.description}</p>}
      {createError && <p className="error">{createError}</p>}

      {flags === null && <p className={styles.muted}>Loading…</p>}
      {flags?.length === 0 && <p className={styles.muted}>No flags yet. Add one above; it starts switched off in both environments.</p>}

      {flags && flags.length > 0 && (
        <div className={styles.table} role="table" aria-label="Flags">
          <div className={styles.head} role="row">
            <span role="columnheader">Flag</span>
            {ENVIRONMENTS.map((environment) => (
              <span key={environment} role="columnheader">
                {environment}
              </span>
            ))}
          </div>

          {flags.map((flag) => (
            <Fragment key={flag.id}>
              <div className={styles.row} role="row">
                <div role="cell">
                  <div className={styles.key}>{flag.key}</div>
                  {flag.description && <div className={styles.description}>{flag.description}</div>}
                </div>
                {ENVIRONMENTS.map((environment) => (
                  <div key={environment} className={styles.envCell} role="cell">
                    <span className={styles.envName} aria-hidden="true">
                      {environment}
                    </span>
                    <Switch
                      on={flag.enabled[environment]}
                      label={`${flag.key} in ${environment}`}
                      disabled={saving === `${flag.id}:${environment}`}
                      onChange={(enabled) => setEnabled(flag, environment, enabled)}
                    />
                    <span className={flag.enabled[environment] ? styles.stateOn : styles.stateOff}>
                      {flag.enabled[environment] ? "On" : "Off"}
                    </span>
                    <button
                      type="button"
                      className={`link ${styles.rulesButton}`}
                      aria-label={`Edit rules for ${flag.key} in ${environment}`}
                      onClick={() => setEditing({ flagId: flag.id, environment })}
                    >
                      {ruleLabel(flag.rules[environment].length)}
                    </button>
                  </div>
                ))}
              </div>

              {editing?.flagId === flag.id && (
                <RulesEditor
                  key={editing.environment}
                  projectId={id}
                  flag={flag}
                  environment={editing.environment}
                  onSaved={(updated) => {
                    replaceFlag(updated);
                    setEditing(null);
                  }}
                  onClose={() => setEditing(null)}
                />
              )}
            </Fragment>
          ))}
        </div>
      )}
      {switchError && <p className="error">{switchError}</p>}

      <ApiKeys projectId={id} />
    </main>
  );
}

function ruleLabel(count: number) {
  if (count === 0) return "Add rules";
  return count === 1 ? "1 rule" : `${count} rules`;
}

type SwitchProps = {
  on: boolean;
  label: string;
  disabled: boolean;
  onChange: (on: boolean) => void;
};

function Switch({ on, label, disabled, onChange }: SwitchProps) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={on}
      aria-label={label}
      className={styles.switch}
      disabled={disabled}
      onClick={() => onChange(!on)}
    />
  );
}
