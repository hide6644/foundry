import createClient, { type Middleware } from "openapi-fetch";
import { getAppLanguage } from "../i18n";
import { getCookie } from "../lib/cookies";
import type { paths } from "./generated/schema";

const UNSAFE_METHODS = new Set(["POST", "PUT", "PATCH", "DELETE"]);
const IGNORED_401_PATHS = new Set(["/api/auth/me", "/api/auth/login"]);

type UnauthorizedHandler = () => void;

let unauthorizedHandler: UnauthorizedHandler | null = null;
let csrfInFlight: Promise<string | undefined> | null = null;

export function setUnauthorizedHandler(handler: UnauthorizedHandler | null): void {
  unauthorizedHandler = handler;
}

export async function ensureCsrfToken(): Promise<string | undefined> {
  const existing = getCookie("XSRF-TOKEN");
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
      .then(() => getCookie("XSRF-TOKEN"))
      .catch(() => undefined)
      .finally(() => {
        csrfInFlight = null;
      });
  }
  return csrfInFlight;
}

async function attachRequestHeaders(method: string, headers: Headers): Promise<void> {
  headers.set("Accept-Language", getAppLanguage());
  if (UNSAFE_METHODS.has(method.toUpperCase())) {
    let token = getCookie("XSRF-TOKEN");
    if (!token) {
      token = await ensureCsrfToken();
    }
    if (token) {
      headers.set("X-XSRF-TOKEN", token);
    }
  }
}

function handleUnauthorizedResponse(url: string, status: number): void {
  if (status !== 401 || !unauthorizedHandler) {
    return;
  }
  let pathname = url;
  try {
    pathname = new URL(url, window.location.origin).pathname;
  } catch {
    // Keep raw URL fallback
  }
  if (!IGNORED_401_PATHS.has(pathname)) {
    unauthorizedHandler();
  }
}

export async function apiFetch(
  input: RequestInfo | URL,
  init: RequestInit = {},
): Promise<Response> {
  const method = init.method ?? (input instanceof Request ? input.method : "GET");
  const headers = new Headers(input instanceof Request ? input.headers : undefined);
  if (init.headers) {
    new Headers(init.headers).forEach((value, key) => {
      headers.set(key, value);
    });
  }
  await attachRequestHeaders(method, headers);

  const response = await globalThis.fetch(input, {
    ...init,
    method,
    headers,
    credentials: "same-origin",
  });
  const url = input instanceof Request ? input.url : String(input);
  handleUnauthorizedResponse(url, response.status);
  return response;
}

const localeAndCsrfMiddleware: Middleware = {
  async onRequest({ request }) {
    await attachRequestHeaders(request.method, request.headers);
    return request;
  },
  async onResponse({ request, response }) {
    handleUnauthorizedResponse(request.url, response.status);
    return response;
  },
};

export const apiClient = createClient<paths>({
  baseUrl: typeof window !== "undefined" ? window.location.origin : "",
  credentials: "same-origin",
  fetch: (request) => globalThis.fetch(request),
});

apiClient.use(localeAndCsrfMiddleware);
