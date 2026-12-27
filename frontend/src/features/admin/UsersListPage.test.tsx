import { QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { apiClient } from "../../api/client";
import type { AuthUser, PagedUserSummary } from "../../api/types";
import { AppContent, createAppQueryClient } from "../../App";
import { setAppLanguage } from "../../i18n";

const adminUser: AuthUser = {
  id: -1,
  username: "administrator",
  firstName: "admin",
  email: "admin@foo.bar",
  enabled: true,
  accountLocked: false,
  version: 0,
  roles: ["ROLE_ADMIN"],
};

const pageData: PagedUserSummary = {
  items: [
    {
      id: -1,
      username: "administrator",
      firstName: "admin",
      email: "admin@foo.bar",
      enabled: true,
      accountLocked: false,
      roles: ["ROLE_ADMIN"],
    },
    {
      id: -2,
      username: "normaluser",
      firstName: "user",
      email: "user@foo.bar",
      enabled: true,
      accountLocked: false,
      roles: ["ROLE_USER"],
    },
  ],
  page: 1,
  size: 5,
  totalElements: 2,
  totalPages: 1,
};

describe("UsersListPage", () => {
  beforeEach(async () => {
    vi.restoreAllMocks();
    await setAppLanguage("en");
    vi.spyOn(globalThis, "fetch").mockResolvedValue(new Response(null, { status: 200 }));
    vi.spyOn(apiClient, "GET").mockImplementation(async (path) => {
      if (path === "/api/auth/me") {
        return { data: adminUser, error: undefined, response: new Response(null, { status: 200 }) } as never;
      }
      if (path === "/api/admin/users") {
        return { data: pageData, error: undefined, response: new Response(null, { status: 200 }) } as never;
      }
      return { data: undefined, error: undefined, response: new Response(null, { status: 404 }) } as never;
    });
  });

  it("supports select-all sync, edit selection guard, and export modal", async () => {
    const client = createAppQueryClient();
    render(
      <QueryClientProvider client={client}>
        <MemoryRouter initialEntries={["/admin/master/users"]}>
          <AppContent />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByText("normaluser")).toBeInTheDocument();

    // Edit with 0 selected shows error banner
    fireEvent.click(screen.getByRole("button", { name: "Edit" }));
    expect(await screen.findByText("Please select a user.")).toBeInTheDocument();

    // Select-all toggles both row checkboxes
    const selectAll = screen.getByLabelText("Select all users");
    fireEvent.click(selectAll);
    expect(screen.getByLabelText("Select administrator")).toBeChecked();
    expect(screen.getByLabelText("Select normaluser")).toBeChecked();

    // Edit with 2 selected shows single-selection error
    fireEvent.click(screen.getByRole("button", { name: "Edit" }));
    expect(await screen.findByText("Please select only one user to edit.")).toBeInTheDocument();

    // Export modal opens with XML / Excel / CSV options
    fireEvent.click(screen.getByRole("button", { name: "Download" }));
    await waitFor(() => {
      expect(screen.getByRole("dialog")).toBeInTheDocument();
    });
    expect(screen.getByRole("button", { name: "XML" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Excel (XLSX)" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "CSV" })).toBeInTheDocument();
  });
});
