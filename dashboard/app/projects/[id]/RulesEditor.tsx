"use client";

import { useEffect, useId, useRef, useState, type FormEvent } from "react";
import { api, ApiError } from "@/lib/api";
import { ignoreHeldEnter } from "@/lib/keyboard";
import type { Environment, Flag, Rule } from "@/lib/types";
import styles from "./RulesEditor.module.css";

const EXAMPLE = `[
  { "users": [ "42", "99" ] },
  { "attribute": "country", "operator": "IN", "values": [ "IN" ], "percent": 20 }
]`;

type Props = {
  projectId: string;
  flag: Flag;
  environment: Environment;
  onEdit: (edited: boolean) => void;
  onSaving: (saving: boolean) => void;
  onSaved: (rules: Rule[]) => void;
  onClose: () => void;
};

export default function RulesEditor({ projectId, flag, environment, onEdit, onSaving, onSaved, onClose }: Props) {
  const [text, setText] = useState(toText(flag.rules[environment]));
  const [errors, setErrors] = useState<string[]>([]);
  const [invalid, setInvalid] = useState(false);
  const [saving, setSaving] = useState(false);
  const form = useRef<HTMLFormElement>(null);
  const editor = useRef<HTMLTextAreaElement>(null);
  const actions = useRef<HTMLDivElement>(null);
  const id = useId();

  useEffect(() => {
    form.current?.scrollIntoView({ block: "nearest" });
    // on a small screen the panel is taller than the window
    actions.current?.scrollIntoView({ block: "nearest" });
    editor.current?.focus({ preventScroll: true });
  }, []);

  function edit(value: string) {
    setText(value);
    onEdit(value !== toText(flag.rules[environment]));
  }

  async function handleSave(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) return;
    setErrors([]);
    setInvalid(false);

    let rules: unknown;
    try {
      rules = text.trim() === "" ? [] : JSON.parse(text);
    } catch {
      showInvalid("That isn't valid JSON. Check the quotes, commas and brackets.");
      return;
    }
    if (!Array.isArray(rules)) {
      showInvalid("Rules must be a list: [ {…}, {…} ]");
      return;
    }
    const problems = rules.flatMap((rule, i) => typeProblems(rule).map((problem) => `Rule ${i + 1} ${problem}`));
    if (problems.length > 0) {
      setErrors(problems);
      setInvalid(true);
      return;
    }

    setSaving(true);
    onSaving(true);
    try {
      const updated = await api<Flag>(`/projects/${projectId}/flags/${flag.id}/environments/${environment}/rules`, {
        method: "PUT",
        body: { rules },
      });
      onSaved(updated.rules[environment]);
      onClose();
    } catch (e) {
      if (!(e instanceof ApiError)) throw e;
      setErrors(toMessages(e));
      setInvalid(e.status === 400);
    } finally {
      setSaving(false);
      onSaving(false);
    }
  }

  function showInvalid(message: string) {
    setErrors([message]);
    setInvalid(true);
  }

  const off = !flag.enabled[environment];
  const errorIds = errors.map((_, i) => `${id}-error-${i}`);
  const describedBy = [...errorIds, ...(off ? [`${id}-off`] : []), `${id}-help`].join(" ");

  return (
    <form ref={form} className={styles.panel} onSubmit={handleSave}>
      <h2 className={styles.title}>
        Rules for{" "}
        <span className={styles.subject}>
          <code>{flag.key}</code> in&nbsp;{environment}
        </span>
      </h2>
      {off && (
        <p id={`${id}-off`} className={styles.off}>
          {environment} is switched off, so nobody gets this flag there yet. Rules only count once it&apos;s on.
        </p>
      )}

      <ul id={`${id}-help`} className={styles.help}>
        <li>
          While the switch is on, rules are checked top to bottom and the first one that matches the user decides. If none
          matches, the flag is off; with no rules at all, it&apos;s on for everyone.
        </li>
        <li>
          A rule matches when everything it sets matches: <code>users</code> (the user ids your app passes) and{" "}
          <code>attribute</code> + <code>operator</code> (<code>IN</code> or <code>NOT_IN</code>) + <code>values</code>, compared
          exactly, capitals included. A user without that attribute never matches, even with <code>NOT_IN</code>.
        </li>
        <li>
          <code>percent</code> (a whole number, 0–100) then turns the flag on for only that share of the matched users, picked by
          user id, separately for each flag.
        </li>
      </ul>

      <textarea
        ref={editor}
        className={styles.editor}
        aria-label={`Rules for ${flag.key} in ${environment}`}
        aria-invalid={invalid}
        aria-describedby={describedBy}
        value={text}
        onChange={(e) => edit(e.target.value)}
        // the Enter that opened the editor may still be held down
        onKeyDown={ignoreHeldEnter}
        placeholder="No rules. Insert example shows the format."
        spellCheck={false}
        readOnly={saving}
        rows={Math.min(16, Math.max(7, text.split("\n").length + 1))}
      />

      {errors.length > 0 && (
        <div className={styles.errors}>
          {errors.map((message, i) => (
            <p key={message} id={errorIds[i]} className="error" role="alert">
              {message}
            </p>
          ))}
        </div>
      )}

      <div ref={actions} className={styles.actions}>
        <button type="submit" aria-disabled={saving}>
          Save rules
        </button>
        <button
          type="button"
          className="link"
          aria-disabled={saving}
          onClick={() => {
            if (!saving) onClose();
          }}
        >
          Cancel
        </button>
        {text.trim() === "" && (
          <button
            type="button"
            className="link"
            aria-disabled={saving}
            onClick={() => {
              if (saving) return;
              edit(EXAMPLE);
              editor.current?.focus({ preventScroll: true });
            }}
          >
            Insert example
          </button>
        )}
      </div>
    </form>
  );
}

// JSON.parse rounds long numeric ids, so ids and values have to be text
function typeProblems(rule: Record<string, unknown> | null) {
  const { users, values, operator, percent } = rule ?? {};
  const notText = (list: unknown) => Array.isArray(list) && list.some((entry) => typeof entry !== "string");

  const problems: string[] = [];
  if (notText(users)) problems.push('users: put each id in quotes, like "42"');
  if (operator != null && operator !== "IN" && operator !== "NOT_IN") problems.push('operator: use "IN" or "NOT_IN"');
  if (notText(values)) problems.push('values: put each value in quotes, like "IN"');
  if (percent != null && !Number.isInteger(percent)) problems.push("percent: use a whole number from 0 to 100");
  return problems;
}

// one rule per line, spaced like the example
function toText(rules: Rule[]) {
  if (rules.length === 0) return "";

  const lines = rules.map((rule) => "  " + JSON.stringify(rule, null, 1).replace(/\n\s*/g, " "));
  return "[\n" + lines.join(",\n") + "\n]";
}

function toMessages(error: ApiError) {
  // several blank entries in one list come back as identical lines
  const fieldMessages = Object.entries(error.fieldErrors).map(([field, message]) => `${fieldName(field)}: ${message}`);
  if (fieldMessages.length > 0) return [...new Set(fieldMessages)].sort((a, b) => a.localeCompare(b, undefined, { numeric: true }));

  // Spring's message for JSON it can't map
  if (error.message === "Failed to read request") {
    return ["The server couldn't read these rules. Check the field names (users, attribute, operator, values, percent), that lists use [ ], and that operator is IN or NOT_IN."];
  }
  return [error.message];
}

// "rules[2].users[0]" -> "Rule 3 users"
function fieldName(field: string) {
  return field
    .replace(/^rules\[(\d+)\]\.?/, (_, index) => `Rule ${Number(index) + 1} `)
    .replace(/\[\d+\]$/, "")
    .trim();
}
