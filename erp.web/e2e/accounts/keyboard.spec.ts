import { randomUUID } from "node:crypto";
import { expect, test } from "@playwright/test";
import { tabTo } from "../support/keyboard";
import { SignInScreen } from "../support/SignInScreen";
import { ADMIN } from "../support/settings";

test("creates an account, changes it and blocks it without a mouse", async ({ page }) => {
	const { keyboard } = page;
	const button = (name: string) => page.getByRole("button", { name });
	const role = (name: string) => page.getByRole("checkbox", { name });
	const ewa = `Ewa ${randomUUID()}`;
	await page.goto("/accounts");
	await new SignInScreen(page).signIn(ADMIN);
	await expect(page.getByRole("table", { name: "Accounts" })).toBeVisible();

	await tabTo(page, button("New account"));
	await keyboard.press("Enter");
	await expect(page.getByRole("dialog").getByLabel("Name")).toBeFocused();
	await keyboard.type(ewa);
	await keyboard.press("Tab");
	await keyboard.type(`${randomUUID()}@example.com`);
	await keyboard.press("Tab");
	await keyboard.type("temporary-of-ewa");
	await tabTo(page, role("Sales"));
	await keyboard.press("Space");
	await keyboard.press("Enter");
	await expect(page.getByRole("dialog")).toHaveCount(0);
	await expect(button("New account")).toBeFocused();

	await tabTo(page, page.getByRole("status").getByRole("link", { name: ewa }));
	await keyboard.press("Enter");
	await expect(page.getByRole("heading", { level: 1 })).toHaveText(ewa);
	await tabTo(page, role("Finance"));
	await keyboard.press("Space");
	await tabTo(page, button("Save roles"));
	await keyboard.press("Enter");
	await expect(page.getByText("Saved", { exact: true })).toBeVisible();

	await tabTo(page, button("Block account"));
	await keyboard.press("Enter");
	await expect(button("Keep active")).toBeFocused();
	await keyboard.press("Tab");
	await keyboard.press("Enter");
	await expect(button("Unblock account")).toBeFocused();
	await expect(page.getByText("Blocked", { exact: true })).toHaveCount(2);
});
