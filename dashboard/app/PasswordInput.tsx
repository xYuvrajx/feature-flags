"use client";

import { useState, type InputHTMLAttributes } from "react";
import styles from "./PasswordInput.module.css";

export default function PasswordInput(props: Omit<InputHTMLAttributes<HTMLInputElement>, "type">) {
  const [visible, setVisible] = useState(false);

  return (
    <span className={styles.box}>
      {/* shown as text, a phone keyboard would capitalize and autocorrect it */}
      <input autoCapitalize="none" autoCorrect="off" spellCheck={false} {...props} type={visible ? "text" : "password"} />
      <button type="button" className={styles.reveal} aria-label={visible ? "Hide password" : "Show password"} onClick={() => setVisible(!visible)}>
        {visible ? "Hide" : "Show"}
      </button>
    </span>
  );
}
