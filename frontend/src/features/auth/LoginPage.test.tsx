import { QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { apiClient } from "../../api/client";
import { AppContent, createAppQueryClient } from "../../App";
import { setAppLanguage } from "../../i18n";

function renderLogin() {
  const client = createAppQueryClient();
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={["/login"]}>
        <AppContent />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe("LoginPage", () => {
  beforeEach(async () => {
    vi.restoreAllMocks();
    await setAppLanguage("en");
    document.cookie = "login_username=remembered_user; path=/";
    vi.spyOn(globalThis, "fetch").mockResolvedValue(new Response(null, { status: 200 }));
    vi.spyOn(apiClient, "GET").mockResolvedValue({
      data: undefined,
      error: undefined,
      response: new Response(null, { status: 401 }),
    });
  });

  it("restores remembered username cookie and focuses password input", async () => {
    renderLogin();
    const usernameInput = await screen.findByLabelText("Username");
    const passwordInput = screen.getByLabelText("Password");

    expect(usernameInput).toHaveValue("remembered_user");
    await waitFor(() => expect(passwordInput).toHaveFocus());
  });

  it("requires username before sending password recovery request", async () => {
    renderLogin();
    const usernameInput = await screen.findByLabelText("Username");
    fireEvent.change(usernameInput, { target: { value: "" } });

    fireEvent.click(screen.getByRole("button", { name: "Forgot your password?" }));
    expect(await screen.findByText("Please enter your username first.")).toBeInTheDocument();
  });
});
