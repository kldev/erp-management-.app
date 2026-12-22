import { expect, type Page, test } from "@playwright/test";
import { addAccount, addPerson, changeRoles } from "../support/accounts";
import { SignInScreen } from "../support/SignInScreen";
import { ADMIN } from "../support/settings";

const card = (page: Page) => {
	const dialog = page.getByRole("dialog", { name: "Set a temporary password" });
	return {
		opener: page.getByRole("button", { name: "Set temporary password" }),
		dialog,
		password: dialog.getByLabel("Temporary password"),
		save: dialog.getByRole("button", { name: "Set password" }),
		done: page.getByText("The temporary password has been set."),
		name: page.getByRole("textbox", { name: "Name" }),
	};
};

async function open(page: Page, id: string) {
	await page.goto(`/accounts/${id}`);
	await new SignInScreen(page).signIn(ADMIN);
	await expect(card(page).name).toBeVisible();
}

test("a forgotten password: the session ends and the new one has to be changed", async ({
	page,
	browser,
}) => {
	const ewa = await addPerson("administrator");
	const context = await browser.newContext();
	const hers = await context.newPage();
	await hers.goto("/");
	await new SignInScreen(hers).signIn(ewa);
	const menu = hers.getByRole("navigation", { name: "Main" });
	await expect(menu).toBeVisible();

	await page.goto(`/accounts?search=${ewa.email}`);
	await new SignInScreen(page).signIn(ADMIN);
	await page.getByRole("table").getByRole("link", { name: ewa.name }).click();
	const { opener, dialog, password, save, done } = card(page);
	await opener.click();
	await expect(dialog).toContainText(`This ends all sessions of ${ewa.name} at once.`);
	await expect(password).toBeFocused();
	await password.fill("second-temporary");
	await save.click();
	await expect(dialog).toHaveCount(0);
	await expect(done).toBeVisible();
	await expect(opener).toBeFocused();
	await expect(page.getByText("The password is temporary.")).toBeVisible();

	await menu.getByRole("link", { name: "Accounts" }).click();
	await expect(hers).toHaveURL(/\/sign-in/);
	await new SignInScreen(hers).signIn(ewa);
	await expect(hers.getByRole("alert")).toBeVisible();
	await new SignInScreen(hers).signIn({ ...ewa, password: "second-temporary" });
	await expect(hers).toHaveURL(/\/change-password/);
	await context.close();
});

test("shows refusals at the field and asks before losing the password", async ({ page }) => {
	const ewa = await addAccount({ name: "Ewa Nowak", roles: ["finance"] });
	const { opener, dialog, password, save, done } = card(page);
	await open(page, ewa.id);
	await opener.click();
	await save.click();
	await expect(password).toHaveAccessibleDescription(/This field is required\.$/);
	await password.fill("abc");
	await save.click();
	await expect(password).toHaveAccessibleDescription(/Too short or too long\.$/);
	await expect(password).toBeFocused();

	await page.keyboard.press("Escape");
	const question = page.getByRole("alertdialog", { name: "Discard the password?" });
	await question.getByRole("button", { name: "Keep editing" }).click();
	await expect(password).toHaveValue("abc");
	await page.keyboard.press("Escape");
	await question.getByRole("button", { name: "Discard" }).click();
	await expect(dialog).toHaveCount(0);

	await opener.click();
	await expect(password).toHaveValue("");
	await expect(password).toHaveAccessibleDescription(/first sign-in\.$/);
	await expect(done).toHaveCount(0);
});

test("a change of somebody else leaves the typed password", async ({ page }) => {
	const ewa = await addAccount({ name: "Ewa Nowak", roles: ["finance"] });
	const { opener, dialog, password, save, done } = card(page);
	await open(page, ewa.id);
	await opener.click();
	await password.fill("second-temporary");
	await changeRoles(ewa, "sales");
	await save.click();
	await expect(dialog.getByRole("alert")).toContainText("Someone changed this in the meantime.");
	await dialog.getByRole("button", { name: "Load current data" }).click();
	await expect(dialog.getByRole("alert")).toHaveCount(0);
	await expect(password).toHaveValue("second-temporary");
	await expect(password).toBeFocused();
	await save.click();
	await expect(done).toBeVisible();
	await expect(page.getByRole("checkbox", { name: "Sales" })).toBeChecked();
});

test("setting it leaves what is entered in the card, and works twice in a row", async ({
	page,
}) => {
	const ewa = await addAccount({ name: "Ewa Nowak", roles: ["finance"] });
	const { opener, dialog, password, save, done, name } = card(page);
	await open(page, ewa.id);
	await name.fill("Ewa Kowalska");
	for (const next of ["second-temporary", "third-temporary"]) {
		await opener.click();
		await password.fill(next);
		await save.dblclick();
		await expect(dialog).toHaveCount(0);
		await expect(done).toBeVisible();
		await expect(name).toHaveValue("Ewa Kowalska");
	}
	await page.getByRole("button", { name: "Save details" }).click();
	await expect(page.getByText("Saved", { exact: true })).toBeVisible();
});

test("the password does not stay in the page", async ({ page }) => {
	const ewa = await addAccount({ name: "Ewa Nowak", roles: ["finance"] });
	const { opener, password, save, done } = card(page);
	await open(page, ewa.id);
	await opener.click();
	await password.fill("second-temporary");
	await save.click();
	await expect(done).toBeVisible();
	expect(await page.content()).not.toContain("second-temporary");
	expect(page.url()).not.toContain("second-temporary");
});
