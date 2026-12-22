import { expect, type Page, test } from "@playwright/test";
import { addAccount, addPerson, block, changeRoles } from "../support/accounts";
import { SignInScreen } from "../support/SignInScreen";
import { ADMIN } from "../support/settings";

const card = (page: Page) => ({
	name: page.getByRole("textbox", { name: "Name" }),
	saveDetails: page.getByRole("button", { name: "Save details" }),
	role: (name: string) => page.getByRole("checkbox", { name }),
	saveRoles: page.getByRole("button", { name: "Save roles" }),
	saved: page.getByText("Saved", { exact: true }),
	block: page.getByRole("button", { name: "Block account" }),
	unblock: page.getByRole("button", { name: "Unblock account" }),
	question: page.getByRole("alertdialog"),
	load: page.getByRole("button", { name: "Load current data" }),
});

async function open(page: Page, id: string) {
	await page.goto(`/accounts/${id}`);
	await new SignInScreen(page).signIn(ADMIN);
	// Not a heading: the sign-in page has one too.
	await expect(page.getByRole("textbox", { name: "Name" })).toBeVisible();
}

test("changes the roles", async ({ page }) => {
	const ewa = await addAccount({ name: "Ewa Nowak", roles: ["finance"] });
	const { role, saveRoles, saved } = card(page);
	await open(page, ewa.id);
	await expect(role("Finance")).toBeChecked();
	await expect(saveRoles).toBeDisabled();

	// Back to the same roles is no change.
	await role("Sales").check();
	await expect(saveRoles).toBeEnabled();
	await role("Sales").uncheck();
	await expect(saveRoles).toBeDisabled();

	await role("Finance").uncheck();
	await saveRoles.click();
	const group = page.getByRole("group", { name: "Roles" });
	await expect(group).toHaveAccessibleDescription("Choose at least one role.");
	await expect(role("Administrator")).toBeFocused();

	await role("Sales").check();
	await saveRoles.click();
	await expect(saved).toBeVisible();
	await page.reload();
	await expect(role("Sales")).toBeChecked();
	await expect(role("Finance")).not.toBeChecked();
});

test("each part saves on its own and leaves the others as they are", async ({ page }) => {
	const ewa = await addAccount({ name: "Ewa Nowak", roles: ["finance"] });
	const { name, saveDetails, role, saveRoles, saved, block, unblock, question, load } = card(page);
	await open(page, ewa.id);
	await name.fill("Ewa Kowalska");
	await role("Sales").check();
	await block.click();
	await question.getByRole("button", { name: "Block account" }).click();
	await expect(unblock).toBeVisible();
	await expect(name).toHaveValue("Ewa Kowalska");
	await expect(role("Sales")).toBeChecked();

	await saveRoles.click();
	await expect(saved).toHaveCount(1);
	await expect(name).toHaveValue("Ewa Kowalska");
	await saveDetails.click();
	await expect(saved).toHaveCount(2);
	await expect(load).toHaveCount(0);

	await page.reload();
	await expect(name).toHaveValue("Ewa Kowalska");
	await expect(role("Sales")).toBeChecked();
	await expect(unblock).toBeVisible();
});

test("blocking asks first and ends the sessions of the person", async ({ page, browser }) => {
	const ewa = await addPerson("administrator");
	const context = await browser.newContext();
	const hers = await context.newPage();
	await hers.goto("/");
	await new SignInScreen(hers).signIn(ewa);
	await expect(hers.getByRole("navigation", { name: "Main" })).toBeVisible();

	await page.goto(`/accounts?search=${ewa.email}`);
	await new SignInScreen(page).signIn(ADMIN);
	await page.getByRole("table").getByRole("link", { name: ewa.name }).click();
	const { block, unblock, question } = card(page);
	await block.click();
	await expect(question).toContainText("This ends all sessions of this person at once.");
	await expect(question.getByRole("button", { name: "Keep active" })).toBeFocused();
	await page.keyboard.press("Enter");
	await expect(question).toHaveCount(0);
	await expect(block).toBeFocused();

	await block.click();
	await question.getByRole("button", { name: "Block account" }).click();
	await expect(unblock).toBeEnabled();
	await expect(unblock).toBeFocused();
	await expect(page.getByText("Blocked", { exact: true })).toHaveCount(2);

	await hers
		.getByRole("navigation", { name: "Main" })
		.getByRole("link", { name: "Accounts" })
		.click();
	await expect(hers).toHaveURL(/\/sign-in/);
	await new SignInScreen(hers).signIn(ewa);
	await expect(hers.getByRole("alert")).toBeVisible();

	await unblock.click();
	await expect(block).toBeEnabled();
	await new SignInScreen(hers).signIn(ewa);
	await expect(hers.getByRole("navigation", { name: "Main" })).toBeVisible();
	await context.close();
});

test("changed roles work from the next click, without signing in again", async ({
	page,
	browser,
}) => {
	const ewa = await addPerson("administrator");
	const context = await browser.newContext();
	const hers = await context.newPage();
	await hers.goto("/");
	await new SignInScreen(hers).signIn(ewa);
	await expect(hers.getByRole("navigation", { name: "Main" })).toBeVisible();

	await page.goto(`/accounts?search=${ewa.email}`);
	await new SignInScreen(page).signIn(ADMIN);
	await page.getByRole("table").getByRole("link", { name: ewa.name }).click();
	const { role, saveRoles, saved } = card(page);
	await role("Administrator").uncheck();
	await role("Finance").check();
	await saveRoles.click();
	await expect(saved).toBeVisible();

	await hers.goto("/accounts");
	await expect(hers.getByRole("heading", { level: 1 })).toHaveText(
		"You have no access to this page",
	);
	await context.close();
});

test("a change of somebody else is noticed also by roles and status", async ({ page }) => {
	const ewa = await addAccount({ name: "Ewa Nowak", roles: ["finance"] });
	const { role, saveRoles, block, unblock, question, load } = card(page);
	await open(page, ewa.id);
	await role("Sales").check();
	await changeRoles(ewa, "warehouse");
	await saveRoles.click();
	await expect(page.getByRole("alert")).toContainText("What you entered is still here.");
	await expect(role("Sales")).toBeChecked();
	await load.click();
	await expect(role("Warehouse")).toBeChecked();
	await expect(role("Sales")).not.toBeChecked();
	await expect(load).toHaveCount(0);

	await changeRoles(ewa, "hr");
	await block.click();
	await question.getByRole("button", { name: "Block account" }).click();
	await expect(page.getByRole("alert")).toContainText("check it before you try again");
	await load.click();
	await expect(role("HR")).toBeChecked();
	await expect(block).toBeEnabled();
	await expect(unblock).toHaveCount(0);
});

test("asking for what is already there does not hide another change", async ({ page }) => {
	const ewa = await addAccount({ name: "Ewa Nowak", roles: ["finance"] });
	const { role, block: button, unblock, question, load } = card(page);
	await open(page, ewa.id);
	await changeRoles(ewa, "sales");
	await block(ewa);
	await button.click();
	await question.getByRole("button", { name: "Block account" }).click();
	await expect(page.getByRole("alert")).toContainText("Someone changed this in the meantime.");
	await load.click();
	await expect(unblock).toBeVisible();
	await expect(role("Sales")).toBeChecked();
});

test("shows a refusal of the status", async ({ page }) => {
	const ewa = await addAccount({ name: "Ewa Nowak", roles: ["finance"] });
	const { block, question } = card(page);
	await open(page, ewa.id);
	await page.route("**/_serverFn/**", (route) =>
		route.request().method() === "POST" ? route.abort() : route.continue(),
	);
	await block.click();
	await question.getByRole("button", { name: "Block account" }).click();
	await expect(page.getByRole("alert")).toBeVisible();
	await expect(block).toBeEnabled();
});

test("the own account has only its details and an explanation", async ({ page }) => {
	const adam = await addPerson("administrator");
	await page.goto(`/accounts?search=${adam.email}`);
	await new SignInScreen(page).signIn(adam);
	await page.getByRole("table").getByRole("link").click();
	const { name, role, saveRoles, block } = card(page);
	await expect(page.getByRole("note")).toContainText("This is your account.");
	await expect(name).toBeEnabled();
	await expect(role("Administrator")).toBeChecked();
	await expect(role("Administrator")).toBeDisabled();
	await expect(saveRoles).toHaveCount(0);
	await expect(block).toHaveCount(0);
	await page.getByRole("link", { name: "Change password" }).click();
	await expect(page).toHaveURL(/\/change-password/);
});
