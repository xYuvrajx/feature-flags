import type { KeyboardEvent } from "react";

// holding Enter repeats the keydown, and each repeat would submit or click again
export function ignoreHeldEnter(event: KeyboardEvent) {
  if (event.key === "Enter" && event.repeat) event.preventDefault();
}
