export const TOKEN_KEY = "token";

// Every demo account has an address like this, set in flag-server's DemoService
export const DEMO_EMAIL = "@demo.invalid";

const UNREACHABLE = "Can't reach the server. Check your connection and try again.";

export class ApiError extends Error {
  status: number;
  fieldErrors: Record<string, string>;

  constructor(status: number, message: string, fieldErrors: Record<string, string> = {}) {
    super(message);
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

export function hasToken() {
  return localStorage.getItem(TOKEN_KEY) !== null;
}

export function saveToken(token: string) {
  localStorage.setItem(TOKEN_KEY, token);
}

// replace() keeps the logged-in page out of history, so Back doesn't bounce off the login page.
export function logout(to = "/login") {
  localStorage.removeItem(TOKEN_KEY);
  window.location.replace(to);
}

type Options = {
  method?: "GET" | "POST" | "PUT" | "DELETE";
  body?: unknown;
};

export async function api<T>(path: string, options: Options = {}): Promise<T> {
  // Login and sign-up answer 401 for a wrong password; that must show as an error, not log you out
  const isAuthCall = path.startsWith("/auth/");
  const method = options.method ?? "GET";

  const headers: Record<string, string> = {};
  const token = localStorage.getItem(TOKEN_KEY);
  if (token && !isAuthCall) headers["Authorization"] = `Bearer ${token}`;
  if (options.body !== undefined) headers["Content-Type"] = "application/json";

  let response: Response;
  try {
    response = await fetch(`/api${path}`, {
      method,
      headers,
      body: options.body === undefined ? undefined : JSON.stringify(options.body),
      // a request lost on the way never gets an answer, so give up and show the error instead of waiting forever
      signal: AbortSignal.timeout(30_000),
    });
  } catch {
    throw new ApiError(0, UNREACHABLE);
  }

  if (response.status === 401 && !isAuthCall) {
    // The reason tells the login page what to say: the session ended, maybe in the middle of a change
    logout(`/login?${method === "GET" ? "expired" : "unsaved"}&next=${encodeURIComponent(window.location.pathname)}`);
    // The browser is already leaving for the login page; an error here would only flash on this one
    return new Promise<T>(() => {});
  }

  const isJson = response.headers.get("Content-Type")?.includes("json");
  const data = isJson ? await response.json().catch(() => null) : null;

  if (!response.ok) {
    // A plain-text 5xx comes from the dashboard's proxy when flag-server is down
    const proxyFailed = !isJson && response.status >= 500;
    const message = proxyFailed ? UNREACHABLE : (data?.detail ?? `Request failed (HTTP ${response.status})`);
    throw new ApiError(response.status, message, data?.errors);
  }
  // Every answer but a revoke's empty 204 is JSON; anything else didn't come from flag-server
  if (data === null && response.status !== 204) throw new ApiError(0, UNREACHABLE);

  return data as T;
}
