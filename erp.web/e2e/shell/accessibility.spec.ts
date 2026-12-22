import { expect, test } from "@playwright/test";
import { check, onEachDevice } from "../support/accessibility";
import { addPerson } from "../support/accounts";
import { openUserMenu, SignInScreen } from "../support/SignInScreen";
import { ADMIN } from "../support/settings";

onEachDevice((width) => {
	test("pages of the application are accessible", async ({ page }) => {
		await page.goto("/");
		await new SignInScreen(page).signIn(ADMIN);
		await expect(page.getByRole("heading", { level: 1 })).toHaveText("Administrator");
		await expect(page.getByRole("link", { name: "Sales this month" })).toBeVisible();
		for (const each of width > 768 ? [768, 1024, width] : [width]) {
			await page.setViewportSize({ width: each, height: 760 });
			await check(page, `home at ${each}`);
		}

		for (const [address, heading] of [
			["/orders", "Orders"],
			["/accounts", "Accounts"],
			["/accounts?search=nobody-like-this", "Accounts"],
			["/change-password", "Change password"],
			["/nothing-here", "Page not found"],
		] as const) {
			await page.goto(address);
			await expect(page.getByRole("heading", { level: 1 })).toHaveText(heading);
			await check(page, address);
		}
	});

	test("no access and the open menus are accessible", async ({ page }) => {
		await page.goto("/accounts");
		await new SignInScreen(page).signIn(await addPerson("warehouse", "purchasing"));
		await expect(page.getByRole("heading", { level: 1 })).toHaveText(/no access/);
		await check(page, "no access");

		if (width < 768) {
			await page.getByRole("button", { name: "Open menu" }).click();
			await expect(page.getByRole("dialog", { name: "Menu" })).toBeVisible();
			await check(page, "menu", true);
		} else {
			await page.getByRole("button", { name: "Hide menu names" }).click();
			await page.getByRole("link", { name: "Products" }).hover();
			await expect(page.getByText("Products").last()).toBeVisible();
			await check(page, "folded menu", true);
		}
		await openUserMenu(page);
		await expect(page.getByRole("menuitem", { name: "Sign out" })).toBeVisible();
		await check(page, "user menu", true);
	});
});
