import { screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { apiClient } from "./api/client";
import { setAppLanguage } from "./i18n";
import { renderApp } from "./test/renderApp";

describe("App shell", () => {
  beforeEach(async () => {
    vi.restoreAllMocks();
    await setAppLanguage("en");
    vi.spyOn(globalThis, "fetch").mockResolvedValue(
      new Response(
        JSON.stringify({ token: "t", headerName: "X-XSRF-TOKEN", parameterName: "_csrf" }),
        {
          status: 200,
        },
      ),
    );
    vi.spyOn(apiClient, "GET").mockResolvedValue({
      data: undefined,
      error: undefined,
      response: new Response(null, { status: 401 }),
    });
  });

  it("redirects unauthenticated user from / to /login", async () => {
    renderApp(["/"]);
    expect(await screen.findByRole("heading", { name: "Sign in to Foundry" })).toBeInTheDocument();
  });

  it("renders standalone 403, 404, and 500 error pages", async () => {
    const { unmount: u1 } = renderApp(["/403"]);
    expect(await screen.findByText("Access Denied")).toBeInTheDocument();
    expect(screen.getByText("403")).toBeInTheDocument();
    u1();

    const { unmount: u2 } = renderApp(["/does-not-exist"]);
    expect(await screen.findByText("Page Not Found")).toBeInTheDocument();
    expect(screen.getByText("404")).toBeInTheDocument();
    u2();

    renderApp(["/500"]);
    expect(await screen.findByText("An Error Has Occurred")).toBeInTheDocument();
    expect(screen.getByText("500")).toBeInTheDocument();
  });
});
