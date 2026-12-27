import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { apiClient } from "./api/client";
import { AppContent, createAppQueryClient } from "./App";
import { setAppLanguage } from "./i18n";

function renderAt(path: string) {
  const client = createAppQueryClient();
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={[path]}>
        <AppContent />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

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
    renderAt("/");
    expect(await screen.findByRole("heading", { name: "Sign in to Foundry" })).toBeInTheDocument();
  });

  it("renders standalone 403, 404, and 500 error pages", async () => {
    const { unmount: u1 } = renderAt("/403");
    expect(await screen.findByText("Access Denied")).toBeInTheDocument();
    expect(screen.getByText("403")).toBeInTheDocument();
    u1();

    const { unmount: u2 } = renderAt("/does-not-exist");
    expect(await screen.findByText("Page Not Found")).toBeInTheDocument();
    expect(screen.getByText("404")).toBeInTheDocument();
    u2();

    renderAt("/500");
    expect(await screen.findByText("An Error Has Occurred")).toBeInTheDocument();
    expect(screen.getByText("500")).toBeInTheDocument();
  });
});
