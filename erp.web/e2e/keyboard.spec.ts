import { randomUUID } from "node:crypto";
import { expect, type Locator, type Page, test } from "@playwright/test";
import { addPerson } from "./accounts";
import { SignInScreen } from "./SignInScreen";
import { ADMIN } from "./settings";

async function tabTo(page: Page, target: Locator) {
	await expect(async () => {
		await page.keyboard.press("Tab");
		await expect(target).toBeFocused({ timeout: 50 });
	}).toPass({ intervals: [0] });
}

test("signs in, opens a page and signs out without a mouse", async ({ page }) => {
	const ewa = await addPerson("sales");
	const { keyboard } = page;
	const screen = new SignInScreen(page);
	await page.goto("/");
	await expect(screen.email).toBeFocused();
	await keyboard.type(ewa.email);
	await keyboard.press("Tab");
	await keyboard.type(ewa.password);
	await keyboard.press("Enter");
	await expect(page.getByRole("heading", { level: 1 })).toHaveText(ewa.name);

	const orders = page
		.getByRole("navigation", { name: "Main" })
		.getByRole("link", { name: "Orders" });
	await tabTo(page, orders);
	await keyboard.press("Enter");
	await expect(page.getByRole("heading", { level: 1 })).toHaveText("Orders");

	const account = page.getByRole("button", { name: "your account" });
	await tabTo(page, account);
	await keyboard.press("Enter");
	await expect(page.getByRole("menuitem", { name: "Change password" })).toBeFocused();
	await keyboard.press("Escape");
	await expect(page.getByRole("menu")).toHaveCount(0);
	await expect(account).toBeFocused();

	await keyboard.press("Enter");
	await expect(page.getByRole("menuitem", { name: "Change password" })).toBeFocused();
	await keyboard.press("ArrowDown");
	await keyboard.press("Enter");
	await expect(page).toHaveURL("/sign-in");
});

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

test("the first Tab offers to skip the menu", async ({ page }) => {
	await page.goto("/nothing-here");
	await new SignInScreen(page).signIn(await addPerson("sales"));
	await expect(page.getByRole("heading", { name: "Page not found" })).toBeVisible();
	await page.reload();

	await page.keyboard.press("Tab");
	const skip = page.getByRole("link", { name: "Skip to content" });
	await expect(skip).toBeFocused();
	await expect(skip).toBeInViewport();
	await page.keyboard.press("Enter");
	await page.keyboard.press("Tab");
	await expect(page.getByRole("main").getByRole("link")).toBeFocused();
});

test.describe("on a phone", () => {
	test.use({ viewport: { width: 360, height: 740 } });

	test("Escape closes the menu and focus returns to its button", async ({ page }) => {
		await page.goto("/");
		await new SignInScreen(page).signIn(await addPerson("sales"));
		const button = page.getByRole("button", { name: "Open menu" });
		await button.focus();
		await page.keyboard.press("Enter");
		const menu = page.getByRole("dialog", { name: "Menu" });
		await expect(menu.locator(":focus")).toHaveCount(1);
		await page.keyboard.press("Escape");
		await expect(menu).toHaveCount(0);
		await expect(button).toBeFocused();
	});
});
