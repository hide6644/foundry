import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it } from "vitest";
import i18n, { LOCALE_STORAGE_KEY, setAppLanguage } from "../../i18n";
import { LanguageSwitcher } from "./LanguageSwitcher";

describe("LanguageSwitcher and i18n", () => {
  beforeEach(async () => {
    window.localStorage.clear();
    await setAppLanguage("ja");
  });

  it("toggles bidirectionally between ja and en without mutating URL query params (MIG-12)", async () => {
    const initialSearch = window.location.search;
    render(<LanguageSwitcher />);

    expect(document.documentElement.lang).toBe("ja");
    expect(screen.getByRole("button", { name: "言語" })).toHaveTextContent("English");
    expect(i18n.t("user.accountExpiredDate")).toBe("アカウント有効期限日時");
    expect(i18n.t("user.credentialsExpiredDate")).toBe("パスワード有効期限日時");

    fireEvent.click(screen.getByRole("button", { name: "言語" }));
    await waitFor(() => expect(document.documentElement.lang).toBe("en"));
    expect(window.localStorage.getItem(LOCALE_STORAGE_KEY)).toBe("en");
    expect(screen.getByRole("button", { name: "Language" })).toHaveTextContent("日本語");
    expect(i18n.t("user.accountExpiredDate")).toBe("Account Expiration Date");
    expect(i18n.t("user.credentialsExpiredDate")).toBe("Password Expiration Date");

    fireEvent.click(screen.getByRole("button", { name: "Language" }));
    await waitFor(() => expect(document.documentElement.lang).toBe("ja"));
    expect(window.localStorage.getItem(LOCALE_STORAGE_KEY)).toBe("ja");
    expect(window.location.search).toBe(initialSearch);
  });
});
