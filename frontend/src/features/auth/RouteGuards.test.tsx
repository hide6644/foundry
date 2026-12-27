import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { apiClient } from "../../api/client";
import type { AuthUser } from "../../api/types";
import { AppContent, createAppQueryClient } from "../../App";
import { setAppLanguage } from "../../i18n";

const regularUser: AuthUser = {
  id: 2,
  username: "normaluser",
  firstName: "Normal",
  lastName: "User",
  email: "user@foo.bar",
  enabled: true,
  accountLocked: false,
  version: 0,
  roles: ["ROLE_USER"],
};

const adminUser: AuthUser = {
  id: 1,
  username: "administrator",
  firstName: "Admin",
  email: "admin@foo.bar",
  enabled: true,
  accountLocked: false,
  version: 0,
  roles: ["ROLE_ADMIN"],
};

function renderWithUser(path: string, user: AuthUser | null) {
  vi.spyOn(apiClient, "GET").mockImplementation(async (apiPath) => {
    if (apiPath === "/api/admin/summary") {
      return {
        data: { totalUsers: 2, enabledUsers: 2, disabledUsers: 0, lockedUsers: 0, activeUsers: 1 },
        error: undefined,
        response: new Response(null, { status: 200 }),
      } as never;
    }
    return {
      data: user ?? undefined,
      error: undefined,
      response: new Response(null, { status: user ? 200 : 401 }),
    } as never;
  });

  const client = createAppQueryClient();
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={[path]}>
        <AppContent />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe("RouteGuards and layout", () => {
  beforeEach(async () => {
    vi.restoreAllMocks();
    await setAppLanguage("en");
    vi.spyOn(globalThis, "fetch").mockResolvedValue(new Response(null, { status: 200 }));
  });

  it("redirects authenticated user from /login to /", async () => {
    renderWithUser("/login", regularUser);
    expect(await screen.findByText("Welcome, Normal.")).toBeInTheDocument();
    expect(screen.getByText("Logged in as: normaluser")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Administration" })).not.toBeInTheDocument();
  });

  it("redirects non-admin user from /admin to /403", async () => {
    renderWithUser("/admin", regularUser);
    expect(await screen.findByText("Access Denied")).toBeInTheDocument();
  });

  it("renders admin layout with sidebar and admin navigation for ROLE_ADMIN", async () => {
    renderWithUser("/admin", adminUser);
    const headings = await screen.findAllByRole("heading", { name: "Administration" });
    expect(headings.length).toBeGreaterThanOrEqual(2);
    expect(screen.getByRole("complementary", { name: "Administration" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Reload Options" })).toBeInTheDocument();
    expect(screen.getByText("Logged in as: administrator")).toBeInTheDocument();
  });
});
