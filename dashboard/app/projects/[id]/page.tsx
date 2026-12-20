"use client";

import { Fragment, useEffect, useRef, useState, type FormEvent } from "react";
import Link from "next/link";
import { useParams } from "next/navigation";
import { api, ApiError, TOKEN_KEY } from "@/lib/api";
import { ignoreHeldEnter } from "@/lib/keyboard";
import { ENVIRONMENTS, type Environment, type Flag, type Project } from "@/lib/types";
import ApiKeys from "./ApiKeys";
import RulesEditor from "./RulesEditor";
import styles from "./page.module.css";

const DISCARD_RULES = "Discard the rules you haven't saved?";
const NOT_FOUND = "It doesn't exist, or it belongs to another account.";

export default function ProjectPage() {
  const { id } = useParams<{ id: string }>();
  const [project, setProject] = useState<Project | null>(null);
  const [flags, setFlags] = useState<Flag[] | null>(null);
  const [loadError, setLoadError] = useState("");
  const [loadAttempt, setLoadAttempt] = useState(0);
  const heading = useRef<HTMLHeadingElement>(null);

  const [key, setKey] = useState("");
  const [description, setDescription] = useState("");
  const [createError, setCreateError] = useState("");
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [creating, setCreating] = useState(false);
  const [added, setAdded] = useState("");

  const [saving, setSaving] = useState<string[]>([]);
  const [switchError, setSwitchError] = useState<{ flagId: number; message: string } | null>(null);
  const [editing, setEditing] = useState<{ flagId: number; environment: Environment } | null>(null);
  const [rulesEdited, setRulesEdited] = useState(false);
  const [rulesSaving, setRulesSaving] = useState(false);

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
        // 400 means the id in the URL isn't a number
        const notFound = e.status === 400 || e.status === 404;
        setLoadError(notFound ? NOT_FOUND : e.message);
      }
    }

    load();
  }, [id, loadAttempt]);

  useEffect(() => {
    if (!project) return;
    const previous = document.title;
    document.title = `${project.name} · Feature flags`;
    // Coming from another page leaves focus on <body>; a screen reader should start at the project's name
    if (document.activeElement === document.body) heading.current?.focus({ preventScroll: true });
    return () => {
      document.title = previous;
    };
  }, [project]);

  // Unsaved rules: ask before a link, Back, a reload or closing the tab throws them away
  useEffect(() => {
    if (!rulesEdited) return;
    const token = localStorage.getItem(TOKEN_KEY);
    const onBeforeUnload = (event: BeforeUnloadEvent) => {
      // A logout, an ended session or another sign-in changed the token: these rules can't be saved from here anyway
      if (localStorage.getItem(TOKEN_KEY) === token) event.preventDefault();
    };
    const onLinkClick = (event: MouseEvent) => {
      const link = (event.target as Element).closest("a[href]");
      // A modified click opens a new tab or window, which leaves this page and its rules alone
      if (!link || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return;
      if (rulesSaving || !window.confirm(DISCARD_RULES)) event.preventDefault();
    };
    // Back and Forward between dashboard pages don't unload the page; only the Navigation API can stop them
    const navigation = "navigation" in window ? (window.navigation as EventTarget) : null;
    const onNavigate = (event: Event) => {
      const { navigationType } = event as Event & { navigationType: string };
      if (navigationType !== "traverse" || !event.cancelable) return;
      if (rulesSaving || !window.confirm(DISCARD_RULES)) event.preventDefault();
    };
    window.addEventListener("beforeunload", onBeforeUnload);
    document.addEventListener("click", onLinkClick, true);
    navigation?.addEventListener("navigate", onNavigate);
    return () => {
      window.removeEventListener("beforeunload", onBeforeUnload);
      document.removeEventListener("click", onLinkClick, true);
      navigation?.removeEventListener("navigate", onNavigate);
    };
  }, [rulesEdited, rulesSaving]);

  async function handleCreate(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (creating) return;
    setCreateError("");

    const trimmedKey = key.trim();
    if (!trimmedKey) {
      setAdded("");
      setFieldErrors({ key: "enter a key, like new-checkout" });
      return;
    }

    setCreating(true);
    setFieldErrors({});

    try {
      const created = await api<Flag>(`/projects/${id}/flags`, { method: "POST", body: { key: trimmedKey, description: description.trim() || null } });
      setKey("");
      setDescription("");
      await loadFlags();
      setAdded(created.key);
    } catch (e) {
      setAdded("");
      if (!(e instanceof ApiError)) throw e;
      // A taken key is the key field's fault, like a badly formed one
      const errors = e.status === 409 ? { key: "already used by another flag in this project" } : e.fieldErrors;
      setFieldErrors(errors);
      setCreateError(Object.keys(errors).length > 0 ? "" : e.message);
    } finally {
      setCreating(false);
    }
  }

  async function setEnabled(flag: Flag, environment: Environment, enabled: boolean) {
    const cell = `${flag.id}:${environment}`;
    setSaving((current) => [...current, cell]);
    setSwitchError(null);

    try {
      const updated = await api<Flag>(`/projects/${id}/flags/${flag.id}/environments/${environment}`, {
        method: "PUT",
        body: { enabled },
      });
      updateFlag(flag.id, (f) => ({ ...f, enabled: { ...f.enabled, [environment]: updated.enabled[environment] } }));
    } catch (e) {
      if (!(e instanceof ApiError)) throw e;
      setSwitchError({ flagId: flag.id, message: `Couldn't switch ${environment} ${enabled ? "on" : "off"}: ${e.message}` });
    } finally {
      setSaving((current) => current.filter((c) => c !== cell));
    }
  }

  // Callers take only the part their request changed: answers can arrive out of order,
  // and an older one mustn't undo a newer change to the other environment
  function updateFlag(flagId: number, change: (flag: Flag) => Flag) {
    setFlags((current) => (current ?? []).map((f) => (f.id === flagId ? change(f) : f)));
  }

  function toggleRules(flagId: number, environment: Environment) {
    if (rulesSaving) return;
    if (rulesEdited && !window.confirm(DISCARD_RULES)) return;
    const isOpen = editing?.flagId === flagId && editing.environment === environment;
    setRulesEdited(false);
    setEditing(isOpen ? null : { flagId, environment });
  }

  function closeRules() {
    if (!editing) return;
    // Focus goes back to the rules link, unless the user moved on elsewhere during a slow save
    const active = document.activeElement;
    const stillInPanel = active === document.body || document.getElementById("rules-panel")?.contains(active);
    setRulesEdited(false);
    setEditing(null);
    if (stillInPanel) document.getElementById(`rules-${editing.flagId}-${editing.environment}`)?.focus();
  }

  if (loadError) {
    return (
      <main>
        <p className="eyebrow">
          <Link href="/projects" className="crumb">
            Projects
          </Link>
        </p>
        <h1>Can&apos;t open this project</h1>
        <p className={styles.intro} role="alert">
          {loadError}
        </p>
        {loadError !== NOT_FOUND && (
          <button
            type="button"
            className="secondary"
            onClick={() => {
              setLoadError("");
              setLoadAttempt((n) => n + 1);
            }}
          >
            Try again
          </button>
        )}
      </main>
    );
  }

  return (
    <main>
      <p className="eyebrow">
        <Link href="/projects" className="crumb">
          Projects
        </Link>
        {project && (
          <>
            {" "}
            / <bdi>{project.name}</bdi>
          </>
        )}
      </p>
      <h1 ref={heading} tabIndex={-1}>
        {project?.name ?? "Loading…"}
      </h1>
      <p className={styles.intro}>Switch a flag here and every app using this project&apos;s API key sees it within a second.</p>

      <form className={styles.create} onSubmit={handleCreate} onKeyDown={ignoreHeldEnter}>
        <label className={styles.keyField}>
          Key
          <input
            className="mono"
            placeholder="e.g. new-checkout"
            value={key}
            onChange={(e) => setKey(e.target.value)}
            maxLength={100}
            spellCheck={false}
            autoCapitalize="off"
            required
            aria-invalid={!!fieldErrors.key}
            aria-describedby={fieldErrors.key ? "key-error key-hint" : "key-hint"}
          />
        </label>
        <div className={styles.keyNotes}>
          {fieldErrors.key && (
            <p id="key-error" className="error" role="alert">
              Key: {fieldErrors.key}
            </p>
          )}
          <p id="key-hint" className={styles.formHint}>
            Lowercase letters, digits and single dashes. Your code looks the flag up by its key, and it can&apos;t be renamed or deleted later.
          </p>
        </div>
        <label className={styles.descriptionField}>
          Description
          <input
            placeholder="What it turns on (optional)"
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            maxLength={255}
            aria-invalid={!!fieldErrors.description}
          />
        </label>
        <button type="submit" aria-disabled={creating}>
          Add flag
        </button>
      </form>
      {fieldErrors.description && (
        <p className="error" role="alert">
          Description: {fieldErrors.description}
        </p>
      )}
      {createError && (
        <p className="error" role="alert">
          {createError}
        </p>
      )}
      {added && (
        <p className={`notice ${styles.added}`} role="status">
          Added <code>{added}</code>. It starts switched off in DEV and PROD.
        </p>
      )}

      {project && flags === null && <p className={styles.muted}>Loading…</p>}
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
                  {switchError?.flagId === flag.id && (
                    <p className="error" role="alert">
                      {switchError.message}
                    </p>
                  )}
                </div>
                {ENVIRONMENTS.map((environment) => {
                  const ruleCount = flag.rules[environment].length;
                  return (
                    <div key={environment} className={styles.envCell} role="cell">
                      <span className={styles.envName} aria-hidden="true">
                        {environment}
                      </span>
                      <Switch
                        on={flag.enabled[environment]}
                        label={`${flag.key} in ${environment}`}
                        busy={saving.includes(`${flag.id}:${environment}`)}
                        onChange={(enabled) => setEnabled(flag, environment, enabled)}
                      />
                      <span className={flag.enabled[environment] ? styles.stateOn : styles.stateOff}>
                        {flag.enabled[environment] ? "On" : "Off"}
                      </span>
                      <button
                        type="button"
                        id={`rules-${flag.id}-${environment}`}
                        className={`link ${styles.rulesButton} ${ruleCount === 0 ? styles.noRules : ""}`}
                        aria-label={`${ruleLabel(ruleCount)} for ${flag.key} in ${environment}`}
                        aria-expanded={editing?.flagId === flag.id && editing.environment === environment}
                        aria-disabled={rulesSaving}
                        onClick={() => toggleRules(flag.id, environment)}
                      >
                        {ruleLabel(ruleCount)}
                      </button>
                    </div>
                  );
                })}
              </div>

              {editing?.flagId === flag.id && (
                <div role="row" id="rules-panel">
                  <div role="cell" aria-colspan={3}>
                    <RulesEditor
                      key={editing.environment}
                      projectId={id}
                      flag={flag}
                      environment={editing.environment}
                      onEdit={() => setRulesEdited(true)}
                      onSaving={setRulesSaving}
                      onSaved={(rules) => updateFlag(flag.id, (f) => ({ ...f, rules: { ...f.rules, [editing.environment]: rules } }))}
                      onClose={closeRules}
                    />
                  </div>
                </div>
              )}
            </Fragment>
          ))}
        </div>
      )}

      {/* Loads alongside the flags, but shows with them, so the list above doesn't push it down */}
      <div hidden={flags === null}>
        <ApiKeys projectId={id} />
      </div>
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
  busy: boolean;
  onChange: (on: boolean) => void;
};

// aria-disabled instead of disabled: a disabled button drops keyboard focus
function Switch({ on, label, busy, onChange }: SwitchProps) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={on}
      aria-label={label}
      aria-disabled={busy}
      className={styles.switch}
      onClick={() => {
        if (!busy) onChange(!on);
      }}
      onKeyDown={ignoreHeldEnter}
    />
  );
}
