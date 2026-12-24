"use client";

import { useEffect, useRef, useState, type CSSProperties } from "react";
import { bucket } from "@/lib/rollout";
import Switch from "../Switch";
import styles from "./RolloutPlay.module.css";

const FLAG = "new-checkout";
const EXAMPLE = 42;
const USERS = Array.from({ length: 100 }, (_, i) => ({ id: i + 1, bucket: bucket(FLAG, String(i + 1)) }));
const EXAMPLE_BUCKET = USERS[EXAMPLE - 1].bucket;

export default function RolloutPlay() {
  const [on, setOn] = useState(true);
  const [percent, setPercent] = useState(25);
  const slider = useRef<HTMLInputElement>(null);

  // the slider can be moved before React is ready
  useEffect(() => setPercent(Number(slider.current?.value)), []);

  const sees = (userBucket: number) => on && userBucket < percent;
  const count = USERS.filter((user) => sees(user.bucket)).length;

  let example = "is back on the old one, like everyone";
  if (on && percent === 100) example = "is one of them, like everyone";
  else if (on) example = percent > EXAMPLE_BUCKET ? "is one of them, and stays in as you go up" : `joins at ${EXAMPLE_BUCKET + 1}%, and then stays in`;

  return (
    <div className={styles.board}>
      <div className={styles.flag}>
        <code>{FLAG}</code>
        <span className={styles.state}>
          <span aria-hidden="true">{on ? "On" : "Off"}</span>
          <Switch on={on} label={`${FLAG} in PROD`} onChange={setOn} />
        </span>
      </div>

      <label className={styles.share}>
        <span>
          Show it to <b>{percent}%</b> of users
        </span>
        <input ref={slider} type="range" min={0} max={100} value={percent} onChange={(e) => setPercent(Number(e.target.value))} style={{ "--filled": `${percent}%` } as CSSProperties} />
      </label>

      <div className={styles.users} aria-hidden="true">
        {USERS.map((user) => (
          <span key={user.id} className={user.id === EXAMPLE ? styles.example : undefined}>
            <span className={styles.toggle} data-on={sees(user.bucket)} />
          </span>
        ))}
      </div>

      <div className={styles.answer}>
        <p role="status">
          <b>{count}</b> of these 100 users see the new checkout
        </p>
        <p>
          <mark>User {EXAMPLE}</mark> {example}
        </p>
      </div>
    </div>
  );
}
