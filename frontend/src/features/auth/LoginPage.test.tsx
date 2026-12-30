import { fireEvent, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { apiClient } from "../../api/client";
import { setAppLanguage } from "../../i18n";
import { renderApp } from "../../test/renderApp";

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
    renderApp(["/login"]);
    const usernameInput = await screen.findByLabelText("Username");
    const passwordInput = screen.getByLabelText("Password");

    expect(usernameInput).toHaveValue("remembered_user");
    await waitFor(() => expect(passwordInput).toHaveFocus());
  });

  it("requires username before sending password recovery request", async () => {
    renderApp(["/login"]);
    const usernameInput = await screen.findByLabelText("Username");
    fireEvent.change(usernameInput, { target: { value: "" } });

    fireEvent.click(screen.getByRole("button", { name: "Forgot your password?" }));
    expect(await screen.findByText("Please enter your username first.")).toBeInTheDocument();
  });
});
