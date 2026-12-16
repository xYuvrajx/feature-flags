"use client";

import { useEffect, useState, type FormEvent } from "react";
import { api, ApiError } from "@/lib/api";
import { ENVIRONMENTS, type ApiKey, type CreatedApiKey, type Environment } from "@/lib/types";
import styles from "./ApiKeys.module.css";

const dateFormat = new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" });

export default function ApiKeys({ projectId }: { projectId: string }) {
  const [keys, setKeys] = useState<ApiKey[] | null>(null);
  const [loadError, setLoadError] = useState("");

  const [name, setName] = useState("");
  const [environment, setEnvironment] = useState<Environment>("DEV");
  const [createError, setCreateError] = useState("");
  const [creating, setCreating] = useState(false);

  const [created, setCreated] = useState<CreatedApiKey | null>(null);
  const [copyMessage, setCopyMessage] = useState("");

  const [confirming, setConfirming] = useState<number | null>(null);
  const [revokeError, setRevokeError] = useState("");

  async function load() {
    try {
      const list = await api<ApiKey[]>(`/projects/${projectId}/api-keys`);
      setKeys(list);
    } catch (e) {
      if (!(e instanceof ApiError)) throw e;
      setLoadError(e.message);
    }
  }

  useEffect(() => {
    load();
  }, [projectId]);

  async function handleCreate(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setCreating(true);
    setCreateError("");

    try {
      const response = await api<CreatedApiKey>(`/projects/${projectId}/api-keys`, { method: "POST", body: { name, environment } });
      setCreated(response);
      setCopyMessage("");
      setName("");
      await load();
    } catch (e) {
      if (!(e instanceof ApiError)) throw e;
      setCreateError(e.fieldErrors.name ?? e.message);
    } finally {
      setCreating(false);
    }
  }

  async function copyKey(key: string) {
    try {
      await navigator.clipboard.writeText(key);
      setCopyMessage("Copied");
    } catch {
      setCopyMessage("Couldn't copy. Select the key and copy it yourself.");
    }
  }

  async function revoke(apiKey: ApiKey) {
    setRevokeError("");

    try {
      await api(`/projects/${projectId}/api-keys/${apiKey.id}`, { method: "DELETE" });
      setConfirming(null);
      await load();
    } catch (e) {
      if (!(e instanceof ApiError)) throw e;
      setRevokeError(`${apiKey.name}: ${e.message}`);
    }
  }

  return (
    <section className={styles.section}>
      <h2>API keys</h2>
      <p className={styles.intro}>
        An app uses a key to download this project&apos;s flags for one environment. Each key is shown only once, when you create it.
      </p>

      <form className={styles.create} onSubmit={handleCreate}>
        <label className={styles.nameField}>
          Name
          <input
            placeholder="shop-backend"
            value={name}
            onChange={(e) => setName(e.target.value)}
            maxLength={100}
            required
          />
        </label>
        <label>
          Environment
          <select value={environment} onChange={(e) => setEnvironment(e.target.value as Environment)}>
            {ENVIRONMENTS.map((env) => (
              <option key={env} value={env}>
                {env}
              </option>
            ))}
          </select>
        </label>
        <button type="submit" disabled={creating}>
          Create key
        </button>
      </form>
      {createError && <p className="error">{createError}</p>}

      {created && (
        <div className={styles.created} role="status">
          <p className={styles.createdTitle}>
            New {created.environment} key <strong>{created.name}</strong>. Copy it now, it won&apos;t be shown again.
          </p>
          <code className={styles.secret}>{created.key}</code>
          <p className={styles.hint}>
            In a Spring Boot app with the flag-client starter, set it as <code>FLAGS_API_KEY</code>.
          </p>
          <div className={styles.createdActions}>
            <button type="button" className="secondary" onClick={() => copyKey(created.key)}>
              Copy key
            </button>
            <button type="button" className="link" onClick={() => setCreated(null)}>
              Done
            </button>
            {copyMessage && <span className={styles.copyMessage}>{copyMessage}</span>}
          </div>
        </div>
      )}

      {loadError && <p className="error">{loadError}</p>}
      {keys === null && !loadError && <p className={styles.muted}>Loading…</p>}
      {keys?.length === 0 && <p className={styles.muted}>No keys yet.</p>}

      {keys && keys.length > 0 && (
        <ul className={styles.list}>
          {keys.map((apiKey) => (
            <li key={apiKey.id} className={apiKey.revokedAt ? `${styles.row} ${styles.revoked}` : styles.row}>
              <div className={styles.what}>
                <span className={styles.name}>{apiKey.name}</span>
                <span className={apiKey.environment === "PROD" ? "tag strong" : "tag"}>{apiKey.environment}</span>
              </div>
              <div className={styles.when}>
                {apiKey.revokedAt ? `Revoked ${dateFormat.format(new Date(apiKey.revokedAt))}` : `Created ${dateFormat.format(new Date(apiKey.createdAt))}`}
              </div>
              <div className={styles.action}>
                {!apiKey.revokedAt && confirming !== apiKey.id && (
                  <button type="button" className="danger" aria-label={`Revoke ${apiKey.name}`} onClick={() => setConfirming(apiKey.id)}>
                    Revoke
                  </button>
                )}
                {confirming === apiKey.id && (
                  <div className={styles.confirm}>
                    <span>Apps using this key stop at once.</span>
                    <button type="button" className="danger" onClick={() => revoke(apiKey)}>
                      Revoke key
                    </button>
                    <button type="button" className="link" onClick={() => setConfirming(null)}>
                      Cancel
                    </button>
                  </div>
                )}
              </div>
            </li>
          ))}
        </ul>
      )}
      {revokeError && <p className="error">{revokeError}</p>}
    </section>
  );
}
