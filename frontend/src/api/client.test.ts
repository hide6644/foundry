import { beforeEach, describe, expect, it, vi } from "vitest";
import { setAppLanguage } from "../i18n";
import { getCookie } from "../lib/cookies";
import { apiClient, apiFetch, setUnauthorizedHandler } from "./client";

describe("apiClient middleware", () => {
  beforeEach(async () => {
    vi.restoreAllMocks();
    setUnauthorizedHandler(null);
    document.cookie = "XSRF-TOKEN=test-xsrf-123; path=/";
    await setAppLanguage("ja");
  });

  it("reads cookie and attaches Accept-Language and X-XSRF-TOKEN headers", async () => {
    expect(getCookie("XSRF-TOKEN")).toBe("test-xsrf-123");

    const fetchSpy = vi.spyOn(globalThis, "fetch").mockResolvedValue(
      new Response(JSON.stringify({ message: "ok" }), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      }),
    );

    await apiClient.POST("/api/auth/logout");

    expect(fetchSpy).toHaveBeenCalledTimes(1);
    const requestArg = fetchSpy.mock.calls[0]?.[0] as Request;
    expect(requestArg.headers.get("Accept-Language")).toBe("ja");
    expect(requestArg.headers.get("X-XSRF-TOKEN")).toBe("test-xsrf-123");
  });

  it("triggers unauthorized handler on non-auth 401 responses", async () => {
    const handler = vi.fn();
    setUnauthorizedHandler(handler);

    vi.spyOn(globalThis, "fetch").mockImplementation(
      async () =>
        new Response(JSON.stringify({ code: "UNAUTHORIZED", message: "no", fieldErrors: [] }), {
          status: 401,
          headers: { "Content-Type": "application/json" },
        }),
    );

    await apiClient.GET("/api/admin/roles");
    expect(handler).toHaveBeenCalledTimes(1);

    handler.mockClear();
    await apiClient.GET("/api/auth/me");
    expect(handler).not.toHaveBeenCalled();

    await apiFetch("/api/admin/users/export?format=csv");
    expect(handler).toHaveBeenCalledTimes(1);
  });
});
