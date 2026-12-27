import createClient, { type Middleware } from "openapi-fetch";
import { getAppLanguage } from "../i18n";
import type { paths } from "./generated/schema";

const UNSAFE_METHODS = new Set(["POST", "PUT", "PATCH", "DELETE"]);
const IGNORED_401_PATHS = new Set(["/api/auth/me", "/api/auth/login"]);

type UnauthorizedHandler = () => void;

let unauthorizedHandler: UnauthorizedHandler | null = null;
let csrfInFlight: Promise<string | undefined> | null = null;

export function setUnauthorizedHandler(handler: UnauthorizedHandler | null): void {
  unauthorizedHandler = handler;
}

export function readCookie(name: string): string | undefined {
  const prefix = `${encodeURIComponent(name)}=`;
  for (const part of document.cookie.split(";")) {
    const trimmed = part.trim();
    if (trimmed.startsWith(prefix)) {
      return decodeURIComponent(trimmed.slice(prefix.length));
    }
  }
  return undefined;
}

export async function ensureCsrfToken(): Promise<string | undefined> {
  const existing = readCookie("XSRF-TOKEN");
  if (existing) {
    return existing;
  }
  if (!csrfInFlight) {
    csrfInFlight = fetch("/api/auth/csrf", {
      method: "GET",
      credentials: "same-origin",
      headers: {
        "Accept-Language": getAppLanguage(),
      },
    })
      .then(() => readCookie("XSRF-TOKEN"))
      .catch(() => undefined)
      .finally(() => {
        csrfInFlight = null;
      });
  }
  return csrfInFlight;
}

const localeAndCsrfMiddleware: Middleware = {
  async onRequest({ request }) {
    request.headers.set("Accept-Language", getAppLanguage());

    if (UNSAFE_METHODS.has(request.method.toUpperCase())) {
      let token = readCookie("XSRF-TOKEN");
      if (!token) {
        token = await ensureCsrfToken();
      }
      if (token) {
        request.headers.set("X-XSRF-TOKEN", token);
      }
    }
    return request;
  },
  async onResponse({ request, response }) {
    if (response.status === 401 && unauthorizedHandler) {
      let pathname = request.url;
      try {
        pathname = new URL(request.url, window.location.origin).pathname;
      } catch {
        // Keep raw URL fallback
      }
      if (!IGNORED_401_PATHS.has(pathname)) {
        unauthorizedHandler();
      }
    }
    return response;
  },
};

export const apiClient = createClient<paths>({
  baseUrl: typeof window !== "undefined" ? window.location.origin : "",
  credentials: "same-origin",
  fetch: (request) => globalThis.fetch(request),
});

apiClient.use(localeAndCsrfMiddleware);
