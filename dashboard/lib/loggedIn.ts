import { DEMO_EMAIL, TOKEN_KEY } from "./api";

// a crafted link can't send you to another site
export const NEXT_PAGE = /^\/(projects(\/\d+)?|account)$/;

// runs before the page is painted
export const SKIP_WHEN_LOGGED_IN = `try {
  const token = localStorage.getItem("${TOKEN_KEY}");
  if (token) {
    const { exp, email } = JSON.parse(atob(token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/")));
    const isDemo = email.endsWith("${DEMO_EMAIL}");
    const next = new URLSearchParams(location.search).get("next") ?? "";
    if (exp * 1000 < Date.now()) localStorage.removeItem("${TOKEN_KEY}");
    else if (!isDemo || location.pathname !== "/signup") location.replace(!isDemo && ${NEXT_PAGE}.test(next) ? next : "/projects");
  }
} catch {}`;
