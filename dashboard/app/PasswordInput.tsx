"use client";

import { useState, type InputHTMLAttributes } from "react";
import styles from "./PasswordInput.module.css";

// A password field with a Show/Hide button inside it
export default function PasswordInput(props: Omit<InputHTMLAttributes<HTMLInputElement>, "type">) {
  const [visible, setVisible] = useState(false);

  return (
    <span className={styles.box}>
      <input {...props} type={visible ? "text" : "password"} />
      <button type="button" className={styles.reveal} aria-pressed={visible} onClick={() => setVisible(!visible)}>
        {visible ? "Hide" : "Show"}
      </button>
    </span>
  );
}
