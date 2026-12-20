"use client";

import { useState, type InputHTMLAttributes } from "react";
import styles from "./PasswordInput.module.css";

// A password field with a Show/Hide button inside it
export default function PasswordInput(props: Omit<InputHTMLAttributes<HTMLInputElement>, "type">) {
  const [visible, setVisible] = useState(false);

  return (
    <span className={styles.box}>
      {/* Shown as text, a phone keyboard would capitalize and autocorrect the password */}
      <input autoCapitalize="none" autoCorrect="off" spellCheck={false} {...props} type={visible ? "text" : "password"} />
      <button type="button" className={styles.reveal} aria-label={visible ? "Hide password" : "Show password"} onClick={() => setVisible(!visible)}>
        {visible ? "Hide" : "Show"}
      </button>
    </span>
  );
}
