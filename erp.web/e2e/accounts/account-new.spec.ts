import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import { addAccount } from "../support/accounts";
import { SignInScreen, signOut } from "../support/SignInScreen";
import { ADMIN } from "../support/settings";

const window = (page: Page) => {
	const dialog = page.getByRole("dialog", { name: "New account" });
	return {
		dialog,
		name: dialog.getByLabel("Name"),
		email: dialog.getByLabel("E-mail"),
		password: dialog.getByLabel("Temporary password"),
		role: (name: string) => dialog.getByRole("checkbox", { name }),
		create: dialog.getByRole("button", { name: "Create account" }),
	};
};
const opener = (page: Page) => page.getByRole("button", { name: "New account" });
const question = (page: Page) =>
	page.getByRole("alertdialog", { name: "Discard the new account?" });

test.beforeEach(async ({ page }) => {
	await page.goto("/accounts");
	await new SignInScreen(page).signIn(ADMIN);
	await expect(page.getByRole("table", { name: "Accounts" })).toBeVisible();
	await opener(page).click();
	await expect(window(page).name).toBeFocused();
});

test("a new person signs in with the given password and changes it", async ({ page }) => {
	const ewa = { email: `ewa.${randomUUID()}@example.com`, password: "temporary-of-ewa" };
	const { name, email, password, role, create, dialog } = window(page);
	await name.fill("Ewa Nowak");
	await email.fill(ewa.email);
	await password.fill(ewa.password);
	await expect(password).toHaveAttribute("type", "password");
	await dialog.getByRole("button", { name: "Show password" }).click();
	await expect(password).toHaveAttribute("type", "text");
	await role("Finance").check();
	await create.click();

	await expect(dialog).toHaveCount(0);
	await expect(page.getByText("The account of Ewa Nowak has been created.")).toBeVisible();
	await page.getByRole("searchbox").fill(ewa.email);
	await expect(page.getByRole("cell", { name: ewa.email })).toBeVisible();

	await signOut(page);
	const screen = new SignInScreen(page);
	await expect(screen.submit).toBeVisible();
	await screen.signIn(ewa);
	await page.getByLabel("Current password").fill(ewa.password);
	await page.getByLabel("New password", { exact: true }).fill("password-of-ewa");
	await page.getByLabel("Repeat new password").fill("password-of-ewa");
	await page.getByRole("button", { name: "Change password" }).click();
	await expect(page).toHaveURL("/");
	await expect(page.getByRole("heading", { level: 1 })).toHaveText("Ewa Nowak");
	await expect(page.getByRole("link", { name: "Accounts" })).toHaveCount(0);
});

test("shows each refusal at its field and keeps what was typed", async ({ page }) => {
	const taken = await addAccount({ name: "Jan Taken", roles: ["hr"] });
	const { name, email, password, role, create, dialog } = window(page);

	await create.click();
	await expect(dialog.getByText("This field is required.")).toHaveCount(3);
	await expect(dialog.getByRole("group", { name: "Roles" })).toHaveAccessibleDescription(
		"Choose at least one role.",
	);
	await expect(name).toBeFocused();

	await name.fill("Ewa Nowak");
	await email.fill("ewa");
	await password.fill("abc");
	await create.click();
	await expect(dialog.getByText("Choose at least one role.")).toBeVisible();
	await expect(role("Administrator")).toBeFocused();

	await role("Sales").check();
	await role("Finance").check();
	await create.click();
	await expect(email).toHaveAccessibleDescription("This value has a wrong format.");
	await expect(password).toHaveAccessibleDescription(/Too short or too long\.$/);
	await expect(email).toBeFocused();

	await email.fill(taken.email.toUpperCase());
	await password.fill("temporary-of-ewa");
	await create.click();
	await expect(email).toHaveAccessibleDescription("Another account already uses this e-mail.");
	await expect(email).toBeFocused();
	await expect(name).toHaveValue("Ewa Nowak");
	await expect(role("Sales")).toBeChecked();

	await email.fill(`ewa.${randomUUID()}@example.com`);
	await create.click();
	await expect(dialog).toHaveCount(0);
});

test("typed text is not lost without a question", async ({ page }) => {
	const { name, dialog } = window(page);
	await page.mouse.click(5, 5);
	await expect(dialog).toBeVisible();
	await page.keyboard.press("Escape");
	await expect(dialog).toHaveCount(0);
	await expect(opener(page)).toBeFocused();

	await opener(page).click();
	await name.fill("Ewa");
	await page.keyboard.press("Escape");
	await expect(question(page).getByRole("button", { name: "Keep editing" })).toBeFocused();
	await page.keyboard.press("Enter");
	await expect(question(page)).toHaveCount(0);
	await expect(name).toHaveValue("Ewa");

	await dialog.getByRole("button", { name: "Cancel" }).click();
	await question(page).getByRole("button", { name: "Discard" }).click();
	await expect(dialog).toHaveCount(0);
	await opener(page).click();
	await expect(name).toHaveValue("");
});

test("while it is saving, nothing is sent twice and the window stays", async ({ page }) => {
	let sent = 0;
	let answer = () => {};
	const answered = new Promise<void>((resolve) => {
		answer = resolve;
	});
	await page.route("**/_serverFn/**", async (route) => {
		if (route.request().method() === "POST") {
			sent++;
			await answered;
		}
		await route.continue();
	});
	const { name, email, password, role, create, dialog } = window(page);
	await name.fill("Ewa Nowak");
	await email.fill(`ewa.${randomUUID()}@example.com`);
	await password.fill("temporary-of-ewa");
	await role("HR").check();
	await create.dblclick();
	await expect(create).toHaveAttribute("aria-busy", "true");
	await page.keyboard.press("Enter");
	await page.keyboard.press("Escape");
	await expect(question(page)).toHaveCount(0);
	await expect(dialog).toBeVisible();

	answer();
	await expect(dialog).toHaveCount(0);
	expect(sent).toBe(1);
});
