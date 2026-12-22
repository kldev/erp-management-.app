import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import { addAccount, addPerson, changeRoles } from "../support/accounts";
import { SignInScreen } from "../support/SignInScreen";
import { ADMIN } from "../support/settings";

/** Tests run at once on one database, so each of them looks only for names of its own. */
const ownName = (name: string) => `${name} ${randomUUID().slice(0, 8)}`;

const rows = (page: Page) => page.getByRole("table", { name: "Accounts" }).locator("tbody tr");
const searchField = (page: Page) => page.getByRole("searchbox", { name: "Name or e-mail" });

async function open(page: Page, address: string) {
	await page.goto(address);
	await new SignInScreen(page).signIn(ADMIN);
	await expect(page.getByRole("heading", { level: 1 })).toHaveText("Accounts");
}

test("shows the accounts and keeps the filters in the address", async ({ page }) => {
	const name = ownName("Kowalska");
	const ewa = await addAccount({ name: `Ewa ${name}`, roles: ["finance", "sales"] });
	const jan = await addAccount({ name: `Jan ${name}`, roles: ["hr"], blocked: true });
	await open(page, "/accounts");

	await searchField(page).fill(name.toLowerCase());
	await expect(rows(page)).toHaveCount(2);
	const cells = rows(page).first().getByRole("cell");
	await expect(cells).toHaveText([
		ewa.name,
		ewa.email,
		"Finance, Sales",
		"Temporary password",
		"Active",
	]);

	await page.getByLabel("Status").selectOption("Blocked");
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page)).toContainText(jan.email);
	await expect(page).toHaveURL(/status=blocked/);

	await page.reload();
	await expect(rows(page)).toContainText(jan.email);
	await expect(searchField(page)).toHaveValue(name.toLowerCase());
	await expect(page.getByLabel("Status")).toHaveValue("blocked");

	await page.getByLabel("Role").selectOption("Finance");
	await expect(page.getByText("No accounts match these filters.")).toBeVisible();
	await page.getByRole("button", { name: "Clear filters" }).click();
	await expect(page).toHaveURL("/accounts");
	await expect(searchField(page)).toHaveValue("");
	await expect(rows(page).first()).toBeVisible();
});

test("goes through the pages, and a new filter starts from the first one", async ({ page }) => {
	const name = ownName("Nowak");
	const numbers = Array.from({ length: 21 }, (_, i) => String(i + 1).padStart(2, "0"));
	await Promise.all(
		numbers.map((number) => addAccount({ name: `${name} ${number}`, roles: ["hr"] })),
	);
	await open(page, `/accounts?search=${encodeURIComponent(name)}`);
	const previous = page.getByRole("button", { name: "Previous" });
	const next = page.getByRole("button", { name: "Next" });

	await expect(rows(page)).toHaveCount(20);
	await expect(previous).toBeDisabled();
	await expect(previous).toHaveCSS("background-color", "rgb(243, 246, 245)");
	await next.click();
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page)).toContainText(`${name} 21`);
	await expect(page.getByText("21–21")).toBeVisible();
	await expect(next).toBeDisabled();
	await expect(page).toHaveURL(/page=2/);

	await page.goBack();
	await expect(rows(page)).toHaveCount(20);
	await page.goForward();
	await expect(rows(page)).toHaveCount(1);

	await page.getByLabel("Status").selectOption("Active");
	await expect(rows(page)).toHaveCount(20);
	await expect(page).not.toHaveURL(/page=/);
});

test("wrong filters in the address are left out", async ({ page }) => {
	const { name, email } = await addAccount({ name: ownName("Zofia"), roles: ["hr"] });
	await open(
		page,
		`/accounts?search=${encodeURIComponent(name)}&status=deleted&role=owner&page=-3`,
	);

	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page)).toContainText(email);
	await expect(page.getByLabel("Status")).toHaveValue("");
});

test("typing leaves one step for the Back button", async ({ page }) => {
	const { name } = await addAccount({ name: ownName("Adam"), roles: ["hr"] });
	await page.goto("/");
	await new SignInScreen(page).signIn(ADMIN);
	await page
		.getByRole("navigation", { name: "Main" })
		.getByRole("link", { name: "Accounts" })
		.click();
	await expect(rows(page).first()).toBeVisible();

	await searchField(page).pressSequentially(name, { delay: 40 });
	await expect(rows(page)).toHaveCount(1);
	await page.goBack();
	await expect(page).toHaveURL("/");
});

test("an administrator who lost the role in the meantime loses the page", async ({ page }) => {
	const adam = await addPerson("administrator");
	await page.goto("/accounts");
	await new SignInScreen(page).signIn(adam);
	await expect(rows(page).first()).toBeVisible();

	await changeRoles(adam, "sales");
	await page.getByLabel("Role").selectOption("HR");

	await expect(page.getByRole("heading", { level: 1 })).toHaveText(/no access/);
	await expect(page.getByRole("navigation", { name: "Main" }).getByRole("link")).toHaveText([
		"ERP",
		"Home",
		"Orders",
		"Customers",
		"Invoices",
		"Products",
		"Categories",
	]);
});

test("on a phone each account is a card", async ({ page }) => {
	await page.setViewportSize({ width: 360, height: 740 });
	const { name, email } = await addAccount({ name: ownName("Maria"), roles: ["warehouse"] });
	await open(page, `/accounts?search=${encodeURIComponent(name)}`);

	const card = page.getByRole("list", { name: "Accounts" }).getByRole("listitem");
	await expect(card).toHaveCount(1);
	for (const text of [name, email, "Warehouse", "Active"]) {
		await expect(card).toContainText(text);
	}
});
