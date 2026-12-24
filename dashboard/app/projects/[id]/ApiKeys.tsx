"use client";

import { useEffect, useRef, useState, type FormEvent, type MouseEvent } from "react";
import { api, ApiError } from "@/lib/api";
import { ignoreHeldEnter } from "@/lib/keyboard";
import { ENVIRONMENTS, type ApiKey, type CreatedApiKey, type Environment } from "@/lib/types";
import styles from "./ApiKeys.module.css";

const dateFormat = new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" });

export default function ApiKeys({ projectId }: { projectId: string }) {
  const [keys, setKeys] = useState<ApiKey[] | null>(null);
  const [loadError, setLoadError] = useState("");
  const lastLoad = useRef(0);

  const [name, setName] = useState("");
  const [environment, setEnvironment] = useState<Environment>("DEV");
  const [createError, setCreateError] = useState("");
  const [nameInvalid, setNameInvalid] = useState(false);
  const [creating, setCreating] = useState(false);
  const nameInput = useRef<HTMLInputElement>(null);

  const [created, setCreated] = useState<CreatedApiKey[]>([]);
  const [copied, setCopied] = useState<{ id: number; message: string } | null>(null);

  const [confirming, setConfirming] = useState<number | null>(null);
  const [revoking, setRevoking] = useState(false);
  const [revokeError, setRevokeError] = useState("");
  const [cancelled, setCancelled] = useState<number | null>(null);

  async function load() {
    const thisLoad = ++lastLoad.current;
    setLoadError("");
    try {
      const list = await api<ApiKey[]>(`/projects/${projectId}/api-keys`);
      // answers can arrive out of order
      if (thisLoad === lastLoad.current) setKeys(list);
    } catch (e) {
      if (!(e instanceof ApiError)) throw e;
      setLoadError(`Couldn't load the keys: ${e.message}`);
    }
  }

  useEffect(() => {
    load();
  }, [projectId]);

  async function handleCreate(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (creating) return;

    const trimmed = name.trim();
    if (!trimmed) {
      setCreateError("Enter a name for the key.");
      setNameInvalid(true);
      return;
    }

    setCreating(true);
    setCreateError("");
    setNameInvalid(false);

    try {
      const response = await api<CreatedApiKey>(`/projects/${projectId}/api-keys`, { method: "POST", body: { name: trimmed, environment } });
      setCreated((current) => [response, ...current]);
      setName("");
      await load();
    } catch (e) {
      if (!(e instanceof ApiError)) throw e;
      setCreateError(e.fieldErrors.name ?? e.message);
      setNameInvalid(!!e.fieldErrors.name);
      // the key may exist even though its answer got lost
      if (e.status === 0) await load();
    } finally {
      setCreating(false);
    }
  }

  async function copyKey({ id, key }: CreatedApiKey) {
    try {
      await navigator.clipboard.writeText(key);
      setCopied({ id, message: "Copied" });
    } catch {
      setCopied({ id, message: "Couldn't copy. Select the key and copy it yourself." });
    }
  }

  // detail is 0 for Enter or Space; a tap shouldn't open the phone's keyboard
  function closeCreated(newKey: CreatedApiKey, event: MouseEvent) {
    setCreated((current) => current.filter((k) => k.id !== newKey.id));
    if (event.detail === 0) nameInput.current?.focus();
  }

  function startRevoke(apiKey: ApiKey) {
    if (revoking) return;
    setConfirming(apiKey.id);
    setRevokeError("");
    setCancelled(null);
  }

  // the key's Revoke button comes back with autoFocus
  function cancelRevoke(apiKey: ApiKey) {
    if (revoking) return;
    setConfirming(null);
    setCancelled(apiKey.id);
  }

  async function revoke(apiKey: ApiKey) {
    if (revoking) return;
    setRevoking(true);
    setRevokeError("");

    try {
      await api(`/projects/${projectId}/api-keys/${apiKey.id}`, { method: "DELETE" });
      setCreated((current) => current.filter((k) => k.id !== apiKey.id));
      await load();
      setConfirming(null);
      // focus goes to the row, unless the user moved on during a slow revoke
      const row = document.getElementById(`key-${apiKey.id}`);
      const active = document.activeElement;
      if (active === document.body || row?.contains(active)) row?.focus();
    } catch (e) {
      if (!(e instanceof ApiError)) throw e;
      setRevokeError(e.message);
    } finally {
      setRevoking(false);
    }
  }

  return (
    <section className={styles.section}>
      <h2>API keys</h2>
      <p className={styles.intro}>
        An app uses a key to download this project&apos;s flags for one environment. Each key is shown only once, when you create it.
      </p>

      <form className={styles.create} onSubmit={handleCreate} onKeyDown={ignoreHeldEnter}>
        <label className={styles.nameField}>
          Name
          <input
            ref={nameInput}
            placeholder="e.g. shop-backend"
            value={name}
            onChange={(e) => {
              setName(e.target.value);
              setCreateError("");
              setNameInvalid(false);
            }}
            maxLength={100}
            required
            aria-invalid={nameInvalid}
            aria-describedby={createError ? "key-create-error" : undefined}
          />
        </label>
        {createError && (
          <p id="key-create-error" className={`error ${styles.createError}`} role="alert">
            {createError}
          </p>
        )}
        <fieldset className={styles.envPicker}>
          <legend>Environment</legend>
          <div className={styles.envOptions}>
            {ENVIRONMENTS.map((env) => (
              <label key={env} className={styles.envOption}>
                <input
                  type="radio"
                  name="environment"
                  value={env}
                  checked={environment === env}
                  onChange={() => setEnvironment(env)}
                />
                {env}
              </label>
            ))}
          </div>
        </fieldset>
        <button type="submit" aria-disabled={creating}>
          Create key
        </button>
      </form>

      {created.map((newKey) => (
        <div key={newKey.id} ref={showNewKey} className={styles.created} role="status">
          <p className={styles.createdTitle}>
            New {newKey.environment} key{" "}
            <strong>
              <bdi>{newKey.name}</bdi>
            </strong>
            . Copy it now, it won&apos;t be shown again.
          </p>
          <code className={styles.secret}>{newKey.key}</code>
          <p className={styles.hint}>
            In a Spring Boot app with the flag-client starter, set it as <code>FLAGS_API_KEY</code>.
          </p>
          <div className={styles.createdActions}>
            <button type="button" className="secondary" onClick={() => copyKey(newKey)}>
              Copy key
            </button>
            <button type="button" className="link" onClick={(event) => closeCreated(newKey, event)}>
              Done
            </button>
            {copied?.id === newKey.id && (
              <span ref={scrollIntoView} className={styles.copyMessage}>
                {copied.message}
              </span>
            )}
          </div>
        </div>
      ))}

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
      {keys === null && !loadError && <p className={styles.muted}>Loading…</p>}
      {keys?.length === 0 && <p className={styles.muted}>No keys yet. Create one above for each app and environment.</p>}

      {keys && keys.length > 0 && (
        <ul className={styles.list}>
          {keys.map((apiKey) => (
            <li
              key={apiKey.id}
              id={`key-${apiKey.id}`}
              tabIndex={-1}
              className={apiKey.revokedAt ? `${styles.row} ${styles.revoked}` : styles.row}
            >
              <div className={styles.what}>
                <span className={styles.name}>{apiKey.name}</span>
                <span className={apiKey.environment === "PROD" ? "tag strong" : "tag"}>{apiKey.environment}</span>
              </div>
              <div className={styles.when}>
                {apiKey.revokedAt ? `Revoked ${dateFormat.format(new Date(apiKey.revokedAt))}` : `Created ${dateFormat.format(new Date(apiKey.createdAt))}`}
              </div>
              <div className={styles.action}>
                {!apiKey.revokedAt && confirming !== apiKey.id && (
                  <button
                    type="button"
                    className="danger"
                    aria-label={`Revoke ${apiKey.name}`}
                    aria-disabled={revoking}
                    autoFocus={cancelled === apiKey.id}
                    onClick={() => startRevoke(apiKey)}
                  >
                    Revoke
                  </button>
                )}
                {confirming === apiKey.id && (
                  <div className={styles.confirm}>
                    <span role="alert">
                      {revokeError
                        ? `Not revoked: ${revokeError}`
                        : "Apps using this key stop getting flag changes now, and see every flag as off after a restart."}
                    </span>
                    <div className={styles.confirmButtons}>
                      <button type="button" className="danger" aria-disabled={revoking} onClick={() => revoke(apiKey)}>
                        Revoke key
                      </button>
                      <button type="button" className="link" aria-disabled={revoking} onClick={() => cancelRevoke(apiKey)} autoFocus>
                        Cancel
                      </button>
                    </div>
                  </div>
                )}
              </div>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}

function scrollIntoView(element: HTMLElement | null) {
  element?.scrollIntoView({ block: "nearest" });
}

// scroll first: focus alone cuts off the box's title on small phones
function showNewKey(box: HTMLDivElement | null) {
  scrollIntoView(box);
  box?.querySelector("button")?.focus();
}
