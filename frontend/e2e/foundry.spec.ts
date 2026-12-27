import { readFileSync } from "node:fs";
import { expect, test, type APIRequestContext } from "@playwright/test";

const MAILPIT_API = "http://localhost:8025/api/v1";

interface MailpitSummary {
  messages: Array<{ ID: string; Subject: string; To: Array<{ Address: string }> }>;
}

interface MailpitMessage {
  Text: string;
}

async function clearMailpit(request: APIRequestContext) {
  await request.delete(`${MAILPIT_API}/messages`);
}

async function waitForEmailUrl(
  request: APIRequestContext,
  recipient: string,
  pathFragment: string,
): Promise<string> {
  for (let attempt = 0; attempt < 30; attempt++) {
    const res = await request.get(`${MAILPIT_API}/messages`);
    if (res.ok()) {
      const list = (await res.json()) as MailpitSummary;
      const match = list.messages.find((m) =>
        m.To.some((addr) => addr.Address.toLowerCase() === recipient.toLowerCase()),
      );
      if (match) {
        const detailRes = await request.get(`${MAILPIT_API}/message/${match.ID}`);
        const detail = (await detailRes.json()) as MailpitMessage;
        const regex = new RegExp(`https?://[^\\s]+${pathFragment}[^\\s]+`);
        const found = detail.Text.match(regex);
        if (found) {
          return found[0];
        }
      }
    }
    await new Promise((r) => setTimeout(r, 300));
  }
  throw new Error(`Timed out waiting for email to ${recipient} containing ${pathFragment}`);
}

test("Foundry end-to-end acceptance flow (R1-R5)", async ({ page, request }) => {
  await clearMailpit(request);

  // Unique suffix per run so re-runs stay isolated
  const suffix = String(Date.now()).slice(-6);
  const signupUser = `e2eu${suffix}`;
  const signupEmail = `${signupUser}@example.com`;
  const adminCreatedUser = `e2ea${suffix}`;
  const csvOkUser = `e2ec${suffix}`;
  const csvOkEmail = `${csvOkUser}@example.com`;
  const cleanupUsers = new Set([signupUser, adminCreatedUser, csvOkUser]);

  // 1. Unauthenticated access redirects to /login + bidirectional language toggle (MIG-12)
  await page.goto("/");
  await expect(page).toHaveURL(/\/login$/);

  const toggleBtn = page.getByRole("button", { name: /言語|Language/ });
  const initialLang = await page.evaluate(() => document.documentElement.lang);
  if (initialLang !== "ja") {
    await toggleBtn.click();
    await expect.poll(() => page.evaluate(() => document.documentElement.lang)).toBe("ja");
  }
  expect(page.url()).not.toContain("locale=");
  await expect(page.getByRole("heading", { name: "Foundry にログイン" })).toBeVisible();

  await page.getByRole("button", { name: "言語" }).click();
  await expect.poll(() => page.evaluate(() => document.documentElement.lang)).toBe("en");
  await expect(page.getByRole("heading", { name: "Sign in to Foundry" })).toBeVisible();
  expect(page.url()).not.toContain("locale=");

  // Switch back to Japanese for MIG-05/MIG-06 checks
  await page.getByRole("button", { name: "Language" }).click();
  await expect.poll(() => page.evaluate(() => document.documentElement.lang)).toBe("ja");

  // 2. Self-signup -> Mailpit -> /signup/verify auto-login -> RBAC /403 check
  await page.getByRole("link", { name: "新規ユーザ登録はこちら" }).click();
  await expect(page).toHaveURL(/\/signup$/);
  await expect(page.getByRole("heading", { name: "新規ユーザ登録" })).toBeVisible();
  await page.getByLabel("ユーザ名").fill(signupUser);
  await page.getByLabel("パスワード", { exact: true }).fill("StrongPass123!");
  await page.getByLabel("パスワード(確認用)").fill("StrongPass123!");
  await page.getByLabel("名前").fill("E2E");
  await page.getByLabel("名字").fill("Taro");
  await page.getByLabel("ｅメール").fill(signupEmail);
  await page.getByRole("button", { name: "登録" }).click();

  await expect(page).toHaveURL(/\/login$/);
  const verifyUrl = await waitForEmailUrl(request, signupEmail, "/signup/verify");
  await page.goto(verifyUrl);
  await expect(page).toHaveURL(/\/$/);
  await expect(page.getByText(`ログイン中: ${signupUser}`)).toBeVisible();

  // Regular user accessing /admin gets /403
  await page.goto("/admin");
  await expect(page).toHaveURL(/\/403$/);
  await expect(page.getByText("アクセスする権限がありません。")).toBeVisible();

  // 3. Self profile edit + password change + relogin
  await page.goto("/profile");
  await expect(page.getByRole("heading", { name: "ユーザ表示画面" })).toBeVisible();
  await page.getByLabel("名前").fill("UpdatedE2E");
  await page.getByRole("button", { name: "更新" }).click();
  await expect(page).toHaveURL(/\/$/);
  await expect(page.getByText("ようこそ、UpdatedE2E さん。")).toBeVisible();

  await page.goto("/profile/password");
  await expect(page.getByRole("heading", { name: "パスワード変更" })).toBeVisible();
  await page.getByLabel("現在のパスワード").fill("StrongPass123!");
  await page.getByLabel("新しいパスワード").fill("NewStrongPass567!");
  await page.getByLabel("パスワード(確認用)").fill("NewStrongPass567!");
  await page.getByRole("button", { name: "更新" }).click();
  await expect(page).toHaveURL(/\/profile$/);

  await page.getByRole("button", { name: "ログアウト" }).click();
  await expect(page).toHaveURL(/\/login$/);

  // 4. Password recovery -> Mailpit -> /password-reset -> login
  await clearMailpit(request);
  await page.getByLabel("ユーザ名").fill(signupUser);
  await page.getByRole("button", { name: "パスワードをお忘れですか？" }).click();
  const resetUrl = await waitForEmailUrl(request, signupEmail, "/password-reset");

  await page.goto(resetUrl);
  await expect(page).toHaveURL(/\/password-reset/);
  await expect(page.getByRole("heading", { name: "パスワードの初期化" })).toBeVisible();
  await page.getByLabel("新しいパスワード").fill("ResetStrongPass9!");
  await page.getByLabel("パスワード(確認用)").fill("ResetStrongPass9!");
  await page.getByRole("button", { name: "更新" }).click();
  await expect(page).toHaveURL(/\/login$/);

  // Login with reset password and reload to verify Redis session persistence
  await expect(page.getByRole("heading", { name: "Foundry にログイン" })).toBeVisible();
  await page.getByLabel("ユーザ名").fill(signupUser);
  await page.getByLabel("パスワード").fill("ResetStrongPass9!");
  await page.getByRole("button", { name: "ログイン" }).click();
  await expect(page).toHaveURL(/\/$/);
  await page.reload();
  await expect(page.getByText(`ログイン中: ${signupUser}`)).toBeVisible();
  await page.getByRole("button", { name: "ログアウト" }).click();
  await expect(page).toHaveURL(/\/login$/);

  // 5. Admin login -> /admin dashboard summary -> active users -> reload -> create user (REF-01/MIG-06)
  await expect(page.getByRole("heading", { name: "Foundry にログイン" })).toBeVisible();
  await page.getByLabel("ユーザ名").fill("administrator");
  await page.getByLabel("パスワード").fill("administrator");
  await page.getByRole("button", { name: "ログイン" }).click();
  await expect(page).toHaveURL(/\/$/);

  await page.goto("/admin");
  await expect(page.getByRole("heading", { name: "システム概要" })).toBeVisible();
  await expect(page.getByText("総ユーザ数")).toBeVisible();
  await expect(page.getByText("オンライン中")).toBeVisible();

  await page.goto("/admin/active-users");
  await expect(page.getByRole("cell", { name: "administrator" })).toBeVisible();

  await page.getByRole("button", { name: "マスタ再読込" }).click();
  await expect(page.getByText("マスタを再読み込みしました。")).toBeVisible();

  // Create user via Admin UI (verify MIG-06 labels & REF-01 no default expiry)
  await page.goto("/admin/master/users/new");
  await expect(page.getByLabel("アカウント有効期限日時")).toBeVisible();
  await expect(page.getByLabel("パスワード有効期限日時")).toBeVisible();
  await expect(page.getByLabel("パスワード有効期限日時")).toHaveValue("");

  await page.getByLabel("ユーザ名").fill(adminCreatedUser);
  await page.getByLabel("パスワード", { exact: true }).fill("AdminStrongPass1!");
  await page.getByLabel("パスワード(確認用)").fill("AdminStrongPass1!");
  await page.getByLabel("名前").fill("AdminCreated");
  await page.getByLabel("名字").fill("User");
  await page.getByLabel("ｅメール").fill(`${adminCreatedUser}@example.com`);
  await page.getByRole("button", { name: "登録" }).click();
  await expect(page).toHaveURL(/\/admin\/master\/users$/);

  // 6. 4-column CSV invite import (REF-13) -> verify invite email in Mailpit
  await clearMailpit(request);
  await page.goto("/admin/master/users/import");
  await expect(page.getByText("取込ファイルレイアウト（4列・パスワード不要）")).toBeVisible();
  await page.getByLabel("CSV").check();
  const csvContent = [
    `"ユーザ名","名前","名字","ｅメール"`,
    `"${csvOkUser}","CsvFirst","CsvLast","${csvOkEmail}"`,
    `"ab","Bad","Row","not-an-email"`,
  ].join("\n");
  await page.getByTestId("import-file-input").setInputFiles({
    name: "users.csv",
    mimeType: "text/csv",
    buffer: Buffer.from(csvContent, "utf-8"),
  });
  await page.getByRole("button", { name: "取込" }).click();
  await expect(page.getByText("1件取り込みました。")).toBeVisible();
  await expect(page.getByRole("heading", { name: "エラー一覧" })).toBeVisible();
  await expect(page.getByRole("cell", { name: "3", exact: true }).first()).toBeVisible();

  const inviteUrl = await waitForEmailUrl(request, csvOkEmail, "/password-reset");
  expect(inviteUrl).toContain(`username=${csvOkUser}`);

  // 7. UsersListPage sort / page size / filtered CSV export / custom ConfirmDialog delete (REF-11/12/14)
  await page.goto(`/admin/master/users?username=${csvOkUser}`);
  await page.getByLabel("表示件数").selectOption("20");
  await expect(page).toHaveURL(/size=20/);
  await page.getByLabel("ｅメール で並び替え").click();
  await expect(page).toHaveURL(/sort=email%2Casc|sort=email,asc/);

  await page.getByRole("button", { name: "出力" }).click();
  const [download] = await Promise.all([
    page.waitForEvent("download"),
    page.getByRole("button", { name: "CSV" }).click(),
  ]);
  const downloadedPath = await download.path();
  expect(downloadedPath).not.toBeNull();
  const exportedCsv = readFileSync(downloadedPath!, "utf-8");
  expect(exportedCsv.split(/\r?\n/)[0]).toContain(`"ユーザ名","名前","名字","ｅメール"`);
  expect(exportedCsv).not.toContain("{bcrypt}");
  expect(exportedCsv).not.toContain("パスワード");
  expect(exportedCsv).toContain(csvOkUser);
  expect(exportedCsv).not.toContain("administrator");

  // Cleanup E2E-created users via row delete button + custom ConfirmDialog (POST bulk-delete)
  for (const target of cleanupUsers) {
    await page.goto(`/admin/master/users?username=${target}`);
    const rowDeleteBtn = page.getByLabel(`${target} を削除`);
    if (await rowDeleteBtn.isVisible()) {
      await rowDeleteBtn.click();
      const dialog = page.getByRole("dialog");
      await expect(dialog).toBeVisible();
      await dialog.getByRole("button", { name: "削除" }).click();
      await expect(page.getByText("1 件のユーザを削除しました。")).toBeVisible();
    }
  }
});
