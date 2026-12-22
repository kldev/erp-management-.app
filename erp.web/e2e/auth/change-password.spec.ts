import { expect, type Page, test } from "@playwright/test";
import { addNewcomer, addPerson } from "../support/accounts";
import { openUserMenu, SignInScreen, signOut } from "../support/SignInScreen";

const WEAK = "Too short, too long or the same as the current password.";

async function change(page: Page, current: string, replacement: string, repeated = replacement) {
	await page.getByLabel("Current password").fill(current);
	await page.getByLabel("New password", { exact: true }).fill(replacement);
	await page.getByLabel("Repeat new password").fill(repeated);
	await page.getByRole("button", { name: "Change password" }).click();
}

test("a temporary password has to be changed before anything else", async ({ page }) => {
	const ewa = await addNewcomer("finance");
	const heading = page.getByRole("heading", { name: "Choose your own password" });
	await page.goto("/?from=mail");
	await new SignInScreen(page).signIn(ewa);
	await expect(heading).toBeVisible();

	await page.goto("/?from=mail");
	await expect(heading).toBeVisible();
	await expect(page.getByRole("link")).toHaveCount(0);

	await change(page, ewa.password, "my-own-password");
	await expect(page).toHaveURL("/?from=mail");
	await expect(page.getByRole("heading", { name: ewa.name })).toBeVisible();
});

test("a person with a temporary password can sign out", async ({ page }) => {
	const ewa = await addNewcomer("finance");
	await page.goto("/");
	await new SignInScreen(page).signIn(ewa);
	await page.getByRole("button", { name: "Sign out" }).click();
	await expect(page).toHaveURL("/sign-in");
});

test("shows each refusal at its field and then changes the password", async ({ page, browser }) => {
	const ewa = await addPerson("finance");
	const screen = new SignInScreen(page);
	const other = await (await browser.newContext()).newPage();
	for (const tab of [page, other]) {
		await tab.goto("/");
		await new SignInScreen(tab).signIn(ewa);
		await expect(tab.getByRole("heading", { name: ewa.name })).toBeVisible();
	}
	await openUserMenu(page);
	await page.getByRole("menuitem", { name: "Change password" }).click();
	const current = page.getByLabel("Current password");
	const replacement = page.getByLabel("New password", { exact: true });
	const repeated = page.getByLabel("Repeat new password");

	await change(page, "", "", "");
	await expect(page.getByText("This field is required.")).toHaveCount(3);
	await expect(current).toBeFocused();

	await change(page, ewa.password, "my-own-password", "my-own-pasword");
	await expect(repeated).toHaveAccessibleDescription("This is not the same as the new password.");
	await expect(repeated).toBeFocused();

	await change(page, ewa.password, "abc");
	await expect(replacement).toHaveAccessibleDescription(WEAK);
	await expect(replacement).toBeFocused();

	await change(page, ewa.password, ewa.password);
	// The text is the same as before, so it does not say that the answer has come.
	await expect(page.getByRole("button", { name: "Change password" })).not.toHaveAttribute(
		"aria-busy",
		"true",
	);
	await expect(replacement).toHaveAccessibleDescription(WEAK);

	await change(page, "wrong", "my-own-password");
	await expect(current).toHaveAccessibleDescription("This is not your current password.");
	await expect(replacement).toHaveAccessibleDescription("");
	await expect(current).toBeFocused();

	await change(page, ewa.password, "my-own-password");
	await expect(page.getByRole("status")).toContainText("Your password has been changed.");
	await expect(current).toHaveValue("");
	await page.getByRole("link", { name: "Home" }).click();
	await expect(page.getByRole("heading", { name: ewa.name })).toBeVisible();

	// The other browser has lost its session, and only the new password works.
	await other.reload();
	await expect(new SignInScreen(other).submit).toBeVisible();
	await signOut(page);
	await screen.signIn(ewa);
	await expect(page.getByRole("alert")).toContainText("Sign-in failed.");
	await screen.signIn({ ...ewa, password: "my-own-password" });
	await expect(page.getByRole("heading", { name: ewa.name })).toBeVisible();
});

test("a person who is not signed in signs in first", async ({ page }) => {
	const ewa = await addPerson("finance");
	await page.goto("/change-password");
	await new SignInScreen(page).signIn(ewa);
	await expect(page.getByRole("heading", { name: "Change password" })).toBeVisible();
});
