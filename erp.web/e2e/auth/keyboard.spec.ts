import { expect, test } from "@playwright/test";
import { addPerson } from "../support/accounts";
import { tabTo } from "../support/keyboard";
import { SignInScreen } from "../support/SignInScreen";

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
