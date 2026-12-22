import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import { addAccount, addPerson, changeRoles, rename } from "../support/accounts";
import { SignInScreen } from "../support/SignInScreen";
import { ADMIN } from "../support/settings";

const card = (page: Page) => ({
	heading: page.getByRole("heading", { level: 1 }),
	name: page.getByRole("textbox", { name: "Name" }),
	email: page.getByRole("textbox", { name: "E-mail" }),
	save: page.getByRole("button", { name: "Save details" }),
	saved: page.getByText("Saved", { exact: true }),
	load: page.getByRole("button", { name: "Load current data" }),
});

async function open(page: Page, address: string) {
	await page.goto(address);
	await new SignInScreen(page).signIn(ADMIN);
	// Not a heading: the sign-in page has one too.
	await expect(page.locator("#content")).toBeVisible();
}

test("opens from the list, changes the details and goes back to the same list", async ({
	page,
}) => {
	const ewa = await addAccount({ name: `Ewa ${randomUUID()}`, roles: ["finance"] });
	const { heading, name, email, save, saved } = card(page);
	await open(page, `/accounts?search=${ewa.email}`);
	await page.getByRole("link", { name: ewa.name }).click();
	await expect(heading).toHaveText(ewa.name);
	await expect(page.getByRole("navigation", { name: "Path" })).toHaveText(
		`AdministrationAccounts${ewa.name}`,
	);
	await expect(page.locator("[aria-current=page]")).toHaveText(["Accounts", ewa.name]);
	await expect(save).toBeDisabled();

	const newEmail = `new.${ewa.email}`;
	await name.fill("  Ewa Kowalska ");
	await email.fill(newEmail);
	await save.click();
	await expect(saved).toBeVisible();
	await expect(heading).toHaveText("Ewa Kowalska");
	await expect(name).toHaveValue("Ewa Kowalska");
	await expect(save).toBeDisabled();

	// The next change goes with the new version.
	await name.fill("Ewa Nowak");
	await expect(saved).toHaveCount(0);
	await name.press("Enter");
	await expect(saved).toBeVisible();
	await page.reload();
	await expect(name).toHaveValue("Ewa Nowak");
	await expect(email).toHaveValue(newEmail);

	await page.goBack();
	await expect(page).toHaveURL(/search=/);
	await expect(page.getByRole("cell", { name: "Ewa Nowak" })).toBeVisible();
});

test("shows refusals at the fields", async ({ page }) => {
	const taken = await addAccount({ name: "Jan Taken", roles: ["hr"] });
	const ewa = await addAccount({ name: "Ewa Nowak", roles: ["finance"] });
	const { name, email, save, saved } = card(page);
	await open(page, `/accounts/${ewa.id}`);

	await name.fill(" ");
	await save.click();
	await expect(name).toHaveAccessibleDescription("This field is required.");
	await expect(name).toBeFocused();

	await name.fill("Ewa Kowalska");
	await email.fill(taken.email);
	await save.click();
	await expect(email).toHaveAccessibleDescription(/Another account already uses this e-mail\.$/);
	await expect(email).toBeFocused();
	await expect(name).toHaveValue("Ewa Kowalska");

	await email.fill(ewa.email);
	await save.click();
	await expect(saved).toBeVisible();
});

test("a change of somebody else does not take away the typed text", async ({ page }) => {
	const ewa = await addAccount({ name: "Ewa Nowak", roles: ["finance"] });
	const { heading, name, save, saved, load } = card(page);
	await open(page, `/accounts/${ewa.id}`);
	await name.fill("Ewa Wójcik");
	await rename(ewa, "Ewa Kowalska");
	await save.click();

	await expect(page.getByRole("alert")).toContainText("Someone changed this in the meantime.");
	await expect(name).toHaveValue("Ewa Wójcik");
	await page.keyboard.press("Enter");
	await expect(name).toHaveValue("Ewa Wójcik");
	await save.click();
	await expect(load).toBeEnabled();
	await expect(saved).toHaveCount(0);

	await load.click();
	await expect(page.getByRole("alert")).toHaveCount(0);
	await expect(name).toHaveValue("Ewa Kowalska");
	await expect(heading).toHaveText("Ewa Kowalska");
	await name.fill("Ewa Wójcik");
	await save.click();
	await expect(saved).toBeVisible();
});

test("loading replaces the text also when only the version has changed", async ({ page }) => {
	const ewa = await addAccount({ name: "Ewa Nowak", roles: ["finance"] });
	const { name, save, load } = card(page);
	await open(page, `/accounts/${ewa.id}`);
	await name.fill("Ewa Wójcik");
	await changeRoles(ewa, "sales");
	await save.click();
	await load.click();
	await expect(name).toHaveValue("Ewa Nowak");
	await expect(save).toBeDisabled();
});

test("data from the background comes in only when nothing is typed", async ({ page }) => {
	const ewa = await addAccount({ name: "Ewa Nowak", roles: ["finance"] });
	const { heading, name } = card(page);
	await page.clock.install();
	await open(page, `/accounts/${ewa.id}`);
	const comeBack = async () => {
		// The data has to be old enough to be read again.
		await page.clock.fastForward(6_000);
		await page.evaluate(() =>
			document.dispatchEvent(new Event("visibilitychange", { bubbles: true })),
		);
	};

	await rename(ewa, "Ewa Kowalska");
	await comeBack();
	await expect(name).toHaveValue("Ewa Kowalska");

	await name.fill("Ewa Wójcik");
	await rename(ewa, "Ewa Zielińska");
	await comeBack();
	await expect(heading).toHaveText("Ewa Zielińska");
	await expect(name).toHaveValue("Ewa Wójcik");
});

test("the own new name is also in the menu", async ({ page }) => {
	const adam = await addPerson("administrator");
	await page.goto(`/accounts?search=${adam.email}`);
	await new SignInScreen(page).signIn(adam);
	await page.getByRole("table").getByRole("link").click();
	const { name, save } = card(page);
	await name.fill("Adam Nowy");
	await save.click();
	await expect(page.getByRole("button", { name: "your account" })).toContainText("Adam Nowy");
});

test("an account that does not exist is not found", async ({ page }) => {
	const missing = [randomUUID(), "not-an-identifier", "..%2Fauth%2Fme"];
	await open(page, `/accounts/${missing[0]}`);
	for (const id of missing) {
		const answer = await page.goto(`/accounts/${id}`);
		expect(answer?.status(), id).toBe(404);
		await expect(card(page).heading).toHaveText("Page not found");
		await expect(page.getByRole("navigation", { name: "Main" })).toBeVisible();
	}
});

test("data that cannot be read can be asked for again", async ({ page }) => {
	const ewa = await addAccount({ name: `Ewa ${randomUUID()}`, roles: ["finance"] });
	const { heading, name } = card(page);
	const again = page.getByRole("button", { name: "Try again" });
	await page.clock.install();
	await open(page, `/accounts?search=${ewa.email}`);
	const link = page.getByRole("link", { name: ewa.name });
	await expect(link).toBeVisible();

	await page.route("**/_serverFn/**", (route) => route.abort());
	await link.click();
	await expect(again).toBeVisible();
	await page.unroute("**/_serverFn/**");
	await again.click();
	await expect(heading).toHaveText(ewa.name);

	// What has been typed stays when only refreshing fails.
	await name.fill("Ewa Kowalska");
	await page.route("**/_serverFn/**", (route) => route.abort());
	await page.clock.fastForward(6_000);
	await page.evaluate(() =>
		document.dispatchEvent(new Event("visibilitychange", { bubbles: true })),
	);
	await expect(again).toBeVisible();
	await expect(name).toHaveValue("Ewa Kowalska");
});

test("on a phone there is a way back to the list", async ({ page }) => {
	await page.setViewportSize({ width: 360, height: 740 });
	const ewa = await addAccount({ name: "Ewa Nowak", roles: ["finance"] });
	await open(page, `/accounts/${ewa.id}`);
	await page.getByRole("link", { name: "Accounts" }).click();
	await expect(page).toHaveURL("/accounts");
});
