import { ignoreHeldEnter } from "@/lib/keyboard";
import styles from "./Switch.module.css";

type Props = {
  on: boolean;
  label: string;
  busy?: boolean;
  onChange: (on: boolean) => void;
};

// aria-disabled instead of disabled: a disabled button drops keyboard focus
export default function Switch({ on, label, busy = false, onChange }: Props) {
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
