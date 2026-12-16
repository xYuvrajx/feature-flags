"use client";

import { useState, type FormEvent } from "react";
import { api, ApiError } from "@/lib/api";
import type { Environment, Flag, Rule } from "@/lib/types";
import styles from "./RulesEditor.module.css";

const EXAMPLE = `[
  {"users": ["42", "99"]},
  {"attribute": "country", "operator": "IN", "values": ["IN"], "percent": 20}
]`;

type Props = {
  projectId: string;
  flag: Flag;
  environment: Environment;
  onSaved: (flag: Flag) => void;
  onClose: () => void;
};

export default function RulesEditor({ projectId, flag, environment, onSaved, onClose }: Props) {
  const [text, setText] = useState(toText(flag.rules[environment]));
  const [errors, setErrors] = useState<string[]>([]);
  const [saving, setSaving] = useState(false);

  async function handleSave(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setErrors([]);

    let rules: unknown;
    try {
      rules = text.trim() === "" ? [] : JSON.parse(text);
    } catch {
      setErrors(["That isn't valid JSON. Check the quotes, commas and brackets."]);
      return;
    }
    if (!Array.isArray(rules)) {
      setErrors(["Rules must be a list: [ {…}, {…} ]"]);
      return;
    }

    setSaving(true);
    try {
      const updated = await api<Flag>(`/projects/${projectId}/flags/${flag.id}/environments/${environment}/rules`, {
        method: "PUT",
        body: { rules },
      });
      onSaved(updated);
    } catch (e) {
      if (!(e instanceof ApiError)) throw e;
      setErrors(toMessages(e));
    } finally {
      setSaving(false);
    }
  }

  return (
    <form className={styles.panel} onSubmit={handleSave}>
      <h3 className={styles.title}>
        Rules for <span className="mono">{flag.key}</span> in {environment}
      </h3>

      <ul className={styles.help}>
        <li>Checked top to bottom; the first rule that matches decides. No rules means everyone, while the switch is on.</li>
        <li>
          A rule can use <code>users</code>, <code>attribute</code> + <code>operator</code> (<code>IN</code> or <code>NOT_IN</code>) +{" "}
          <code>values</code>, and <code>percent</code> (0–100). Everything in one rule must match.
        </li>
      </ul>

      <textarea
        className={styles.editor}
        aria-label={`Rules for ${flag.key} in ${environment}`}
        value={text}
        onChange={(e) => setText(e.target.value)}
        placeholder={EXAMPLE}
        spellCheck={false}
        wrap="off"
        rows={7}
      />

      {errors.map((message) => (
        <p key={message} className="error">
          {message}
        </p>
      ))}

      <div className={styles.actions}>
        <button type="submit" disabled={saving}>
          Save rules
        </button>
        <button type="button" className="link" onClick={() => setText(EXAMPLE)}>
          Insert example
        </button>
        <button type="button" className="link" onClick={onClose}>
          Cancel
        </button>
      </div>
    </form>
  );
}

// One rule per line reads better than JSON.stringify's fully expanded output
function toText(rules: Rule[]) {
  if (rules.length === 0) return "";

  const lines = rules.map((rule) => "  " + JSON.stringify(rule));
  return "[\n" + lines.join(",\n") + "\n]";
}

function toMessages(error: ApiError) {
  const fieldMessages = Object.entries(error.fieldErrors).map(([field, message]) => `${field}: ${message}`);
  if (fieldMessages.length > 0) return fieldMessages;

  // Spring's message for JSON it can't map, e.g. "user" instead of "users" or "in" instead of "IN"
  if (error.message === "Failed to read request") {
    return ["The server couldn't read these rules. Check the field names (users, attribute, operator, values, percent), that lists use [ ], and that operator is IN or NOT_IN."];
  }
  return [error.message];
}
