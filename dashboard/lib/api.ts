const TOKEN_KEY = "token";

export class ApiError extends Error {
  status: number;
  fieldErrors: Record<string, string>;

  constructor(status: number, message: string, fieldErrors: Record<string, string> = {}) {
    super(message);
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

export function saveToken(token: string) {
  localStorage.setItem(TOKEN_KEY, token);
}

export function logout() {
  localStorage.removeItem(TOKEN_KEY);
  window.location.href = "/login";
}

type Options = {
  method?: "GET" | "POST" | "PUT" | "DELETE";
  body?: unknown;
};

export async function api<T>(path: string, options: Options = {}): Promise<T> {
  // Login and sign-up answer 401 for a wrong password; that must show as an error, not log you out
  const isAuthCall = path.startsWith("/auth/");

  const headers: Record<string, string> = {};
  const token = localStorage.getItem(TOKEN_KEY);
  if (token && !isAuthCall) headers["Authorization"] = `Bearer ${token}`;
  if (options.body !== undefined) headers["Content-Type"] = "application/json";

  const response = await fetch(`/api${path}`, {
    method: options.method ?? "GET",
    headers,
    body: options.body === undefined ? undefined : JSON.stringify(options.body),
  });

  if (response.status === 401 && !isAuthCall) {
    logout();
    throw new ApiError(401, "Please log in again");
  }

  const isJson = response.headers.get("Content-Type")?.includes("json");
  const data = isJson ? await response.json() : null;

  if (!response.ok) {
    const message = data?.detail ?? `Request failed (HTTP ${response.status})`;
    throw new ApiError(response.status, message, data?.errors);
  }

  return data as T;
}
