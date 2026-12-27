import { QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { apiClient } from "../../api/client";
import type { AuthUser, UserImportResult } from "../../api/types";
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

describe("UserImportPage", () => {
  beforeEach(async () => {
    vi.restoreAllMocks();
    await setAppLanguage("en");
    document.cookie = "XSRF-TOKEN=csrf-tok; path=/";
    vi.spyOn(apiClient, "GET").mockResolvedValue({
      data: adminUser,
      error: undefined,
      response: new Response(null, { status: 200 }),
    } as never);
  });

  it("enforces 2MB limit and renders partial-success error table", async () => {
    const mockResult: UserImportResult = {
      successCount: 1,
      errors: [{ rowNo: 3, fieldName: "E-Mail", message: "must be a well-formed email address" }],
    };
    vi.spyOn(globalThis, "fetch").mockResolvedValue(
      new Response(JSON.stringify(mockResult), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      }),
    );

    const client = createAppQueryClient();
    render(
      <QueryClientProvider client={client}>
        <MemoryRouter initialEntries={["/admin/master/users/import"]}>
          <AppContent />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByRole("heading", { name: "Import Users" })).toBeInTheDocument();
    expect(screen.getByText("Import File Layout (4 Columns, No Password)")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Download CSV Sample" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Download XML Sample" })).toBeInTheDocument();
    fireEvent.click(screen.getByLabelText("CSV"));

    const fileInput = screen.getByTestId("import-file-input");
    const bigFile = new File([new Uint8Array(2 * 1024 * 1024 + 1)], "big.csv", {
      type: "text/csv",
    });
    fireEvent.change(fileInput, { target: { files: [bigFile] } });
    fireEvent.click(screen.getByRole("button", { name: "Upload" }));
    expect(await screen.findByText("File size must be 2MB or less.")).toBeInTheDocument();

    const csvFile = new File(["username,firstName,lastName,email\n"], "users.csv", {
      type: "text/csv",
    });
    fireEvent.change(fileInput, { target: { files: [csvFile] } });
    fireEvent.click(screen.getByRole("button", { name: "Upload" }));

    expect(await screen.findByText("1 user(s) imported.")).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Import Errors" })).toBeInTheDocument();
    expect(screen.getByText("3")).toBeInTheDocument();
    expect(screen.getByText("E-Mail")).toBeInTheDocument();
    expect(screen.getByText("must be a well-formed email address")).toBeInTheDocument();
  });
});
