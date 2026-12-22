import { expect, test } from "@playwright/test";
import { check, onEachDevice } from "../support/accessibility";
import { addAccount, addPerson, rename } from "../support/accounts";
import { SignInScreen } from "../support/SignInScreen";
import { ADMIN } from "../support/settings";

onEachDevice(() => {
	test("the window of a new account is accessible", async ({ page }) => {
		await page.goto("/accounts");
		await new SignInScreen(page).signIn(ADMIN);
		await page.getByRole("button", { name: "New account" }).click();
		await page.getByRole("button", { name: "Create account" }).click();
		await expect(page.getByText("Choose at least one role.")).toBeVisible();
		await check(page, "new account", true);

		await page.getByRole("textbox", { name: "Name" }).fill("Ewa");
		await page.keyboard.press("Escape");
		await expect(page.getByRole("alertdialog")).toBeVisible();
		await check(page, "question", true);
	});

	test("the own account page is accessible", async ({ page }) => {
		const adam = await addPerson("administrator");
		await page.goto(`/accounts?search=${adam.email}`);
		await new SignInScreen(page).signIn(adam);
		// Narrow screens show the list twice, as a table and as cards.
		await page.getByRole("link", { name: adam.name }).filter({ visible: true }).click();
		await expect(page.getByRole("note")).toBeVisible();
		await check(page, "own account");
	});

	test("the account page is accessible", async ({ page }) => {
		const account = await addAccount({ name: `Ewa ${"Nowak-".repeat(20)}`, roles: ["hr"] });
		await page.goto(`/accounts/${account.id}`);
		await new SignInScreen(page).signIn(ADMIN);
		await expect(page.getByRole("heading", { level: 1 })).toHaveText(account.name);
		await check(page, "account");
		await page.getByRole("button", { name: "Block account" }).click();
		await expect(page.getByRole("alertdialog")).toBeVisible();
		await check(page, "question before blocking");
		await page.getByRole("button", { name: "Keep active" }).click();
		await page.getByRole("button", { name: "Set temporary password" }).click();
		await page.getByRole("button", { name: "Set password" }).click();
		await expect(page.getByText("This field is required.")).toBeVisible();
		await check(page, "temporary password");
		await page.getByRole("button", { name: "Cancel" }).click();

		await rename(account, "Ewa Kowalska");
		await page.getByRole("textbox", { name: "Name" }).fill("Ewa");
		await page.getByRole("button", { name: "Save details" }).click();
		await expect(page.getByRole("alert")).toContainText("in the meantime");
		await check(page, "outdated account");
	});
});
