import { QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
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
  size: 10,
  totalElements: 2,
  totalPages: 1,
};

describe("UsersListPage", () => {
  beforeEach(async () => {
    vi.restoreAllMocks();
    await setAppLanguage("en");
    vi.spyOn(globalThis, "fetch").mockResolvedValue(new Response(null, { status: 200 }));
  });

  it("supports row actions, confirm dialog, bulk delete, sort, page size, and export modal", async () => {
    const getSpy = vi.spyOn(apiClient, "GET").mockImplementation(async (path) => {
      if (path === "/api/auth/me") {
        return {
          data: adminUser,
          error: undefined,
          response: new Response(null, { status: 200 }),
        } as never;
      }
      if (path === "/api/admin/users") {
        return {
          data: pageData,
          error: undefined,
          response: new Response(null, { status: 200 }),
        } as never;
      }
      return {
        data: undefined,
        error: undefined,
        response: new Response(null, { status: 404 }),
      } as never;
    });

    const postSpy = vi.spyOn(apiClient, "POST").mockResolvedValue({
      data: { deletedCount: 1, selfDeleted: false },
      error: undefined,
      response: new Response(null, { status: 200 }),
    } as never);

    const client = createAppQueryClient();
    render(
      <QueryClientProvider client={client}>
        <MemoryRouter initialEntries={["/admin/master/users"]}>
          <AppContent />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByText("normaluser")).toBeInTheDocument();
    expect(screen.getByText("Administrator")).toBeInTheDocument();
    expect(screen.getByText("User")).toBeInTheDocument();
    expect(screen.queryByText("ROLE_ADMIN")).not.toBeInTheDocument();
    expect(screen.queryByText("ROLE_USER")).not.toBeInTheDocument();

    // Row edit link points to edit page
    expect(screen.getByLabelText("Edit normaluser")).toHaveAttribute(
      "href",
      "/admin/master/users/-2",
    );

    // Row delete opens ConfirmDialog; Cancel closes it without calling API
    fireEvent.click(screen.getByLabelText("Delete normaluser"));
    const singleDialog = await screen.findByRole("dialog");
    expect(within(singleDialog).getByText("Delete user normaluser?")).toBeInTheDocument();
    fireEvent.click(within(singleDialog).getByRole("button", { name: "Cancel" }));
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    expect(postSpy).not.toHaveBeenCalled();

    // Confirm single-row delete calls POST /api/admin/users/bulk-delete
    fireEvent.click(screen.getByLabelText("Delete normaluser"));
    const confirmDialog = await screen.findByRole("dialog");
    fireEvent.click(within(confirmDialog).getByRole("button", { name: "Delete" }));
    await waitFor(() => {
      expect(postSpy).toHaveBeenCalledWith("/api/admin/users/bulk-delete", {
        body: { userIds: [-2] },
      });
    });

    // Select-all toggles both row checkboxes and enables bulk delete button
    const selectAll = screen.getByLabelText("Select all users");
    fireEvent.click(selectAll);
    expect(screen.getByLabelText("Select administrator")).toBeChecked();
    expect(screen.getByLabelText("Select normaluser")).toBeChecked();
    expect(screen.getByRole("button", { name: "Delete Selected (2)" })).toBeEnabled();

    // Sort by Email updates query param
    fireEvent.click(screen.getByLabelText("Sort by Email"));
    await waitFor(() => {
      expect(getSpy).toHaveBeenCalledWith(
        "/api/admin/users",
        expect.objectContaining({
          params: expect.objectContaining({
            query: expect.objectContaining({ sort: "email,asc" }),
          }),
        }),
      );
    });

    // Page size change updates query param
    fireEvent.change(screen.getByLabelText("Rows per page"), { target: { value: "20" } });
    await waitFor(() => {
      expect(getSpy).toHaveBeenCalledWith(
        "/api/admin/users",
        expect.objectContaining({
          params: expect.objectContaining({
            query: expect.objectContaining({ size: 20, page: 1 }),
          }),
        }),
      );
    });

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
