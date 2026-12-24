import type { User } from "./types";

export const TOKEN_KEY = "token";

// set in flag-server's DemoService
export const DEMO_EMAIL = "@demo.invalid";

const UNREACHABLE = "Can't reach the server. Check your connection and try again.";
const STORAGE_BLOCKED = "Your browser is blocking storage for this site. Allow it to log in.";

export class ApiError extends Error {
  status: number;
  fieldErrors: Record<string, string>;

  constructor(status: number, message: string, fieldErrors: Record<string, string> = {}) {
    super(message);
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

// a browser that blocks site storage throws on every use of it
function readToken() {
  try {
    return localStorage.getItem(TOKEN_KEY);
  } catch {
    return null;
  }
}

export function hasToken() {
  return readToken() !== null;
}

// the login token carries the id and email that /me answers with
export function tokenUser(): User | null {
  try {
    const payload = (localStorage.getItem(TOKEN_KEY) ?? "").split(".")[1].replace(/-/g, "+").replace(/_/g, "/");
    const claims = JSON.parse(new TextDecoder().decode(Uint8Array.from(atob(payload), (c) => c.charCodeAt(0))));
    return typeof claims.email === "string" ? { id: Number(claims.sub), email: claims.email } : null;
  } catch {
    return null;
  }
}

export function saveToken(token: string) {
  try {
    localStorage.setItem(TOKEN_KEY, token);
  } catch {
    throw new ApiError(0, STORAGE_BLOCKED);
  }
}

// replace() keeps the logged-in page out of history
export function logout(to = "/login") {
  localStorage.removeItem(TOKEN_KEY);
  window.location.replace(to);
}

type Options = {
  method?: "GET" | "POST" | "PUT" | "DELETE";
  body?: unknown;
};

export async function api<T>(path: string, options: Options = {}): Promise<T> {
  // the server answers an odd address with a 401, which would log you out
  if (!/^[\w/-]+$/.test(path)) throw new ApiError(400, "This address isn't valid.");

  // a 401 from /auth/ means wrong password, not expired session
  const isAuthCall = path.startsWith("/auth/");
  const method = options.method ?? "GET";

  const headers: Record<string, string> = {};
  const token = readToken();
  if (token && !isAuthCall) headers["Authorization"] = `Bearer ${token}`;
  if (options.body !== undefined) headers["Content-Type"] = "application/json";

  let response: Response;
  try {
    response = await fetch(`/api${path}`, {
      method,
      headers,
      body: options.body === undefined ? undefined : JSON.stringify(options.body),
      // a lost request never gets an answer
      signal: AbortSignal.timeout(30_000),
    });
  } catch {
    throw new ApiError(0, UNREACHABLE);
  }

  if (response.status === 401 && !isAuthCall) {
    logout(`/login?${method === "GET" ? "expired" : "unsaved"}&next=${encodeURIComponent(window.location.pathname)}`);
    // the browser is already leaving, an error here would only flash
    return new Promise<T>(() => {});
  }

  const isJson = response.headers.get("Content-Type")?.includes("json");
  const data = isJson ? await response.json().catch(() => null) : null;

  if (!response.ok) {
    // a plain-text 5xx comes from the dashboard's proxy when flag-server is down
    const proxyFailed = !isJson && response.status >= 500;
    const message = proxyFailed ? UNREACHABLE : (data?.detail ?? `Request failed (HTTP ${response.status})`);
    throw new ApiError(response.status, message, data?.errors);
  }
  // only a 204 has no JSON; anything else didn't come from flag-server
  if (data === null && response.status !== 204) throw new ApiError(0, UNREACHABLE);

  return data as T;
}
