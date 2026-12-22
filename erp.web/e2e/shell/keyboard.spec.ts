import { expect, test } from "@playwright/test";
import { addPerson } from "../support/accounts";
import { SignInScreen } from "../support/SignInScreen";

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
