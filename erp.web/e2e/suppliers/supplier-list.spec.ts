import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import { addPerson } from "../support/accounts";
import { newTaxNumber } from "../support/customers";
import { SignInScreen } from "../support/SignInScreen";
import { addSupplier } from "../support/suppliers";

/** Tests run at once on one database, so each of them looks only for names of its own. */
const ownName = (name: string) => `${name} ${randomUUID().slice(0, 8)}`;

const rows = (page: Page) => page.getByRole("table", { name: "Suppliers" }).locator("tbody tr");
const searchField = (page: Page) =>
	page.getByRole("searchbox", { name: "Name, e-mail or tax number" });

async function open(page: Page, address: string) {
	await page.goto(address);
	await new SignInScreen(page).signIn(await addPerson("purchasing"));
	await expect(page.getByRole("heading", { level: 1 })).toHaveText("Suppliers");
}

test("shows the suppliers and keeps the filters in the address", async ({ page }) => {
	const name = ownName("Biuro");
	const taxNumber = newTaxNumber();
	await addSupplier({
		name: `A ${name}`,
		taxNumber,
		address: { street: "Hauptstraße 1", postalCode: "10115", city: "Berlin", country: "DE" },
	});
	await addSupplier({ name: `B ${name}` });
	await addSupplier({ name: `C ${name}`, inactive: true });
	await open(page, "/suppliers");

	await searchField(page).fill(name.toUpperCase());
	await expect(rows(page)).toHaveCount(3);
	await expect(rows(page).first().getByRole("cell")).toHaveText([
		`A ${name}`,
		`DE ${taxNumber.number}`,
		"Berlin",
		"Germany",
		"Active",
	]);

	await page.getByLabel("Status").selectOption("Inactive");
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page)).toContainText(`C ${name}`);
	await expect(page).toHaveURL(/status=inactive/);

	await page.reload();
	await expect(rows(page)).toHaveCount(1);
	await expect(searchField(page)).toHaveValue(name.toUpperCase());
	await expect(page.getByLabel("Status")).toHaveValue("inactive");

	await searchField(page).fill(randomUUID());
	await expect(page.getByText("No suppliers match these filters.")).toBeVisible();
	await page.getByRole("button", { name: "Clear filters" }).click();
	await expect(page).toHaveURL("/suppliers");
	await expect(searchField(page)).toHaveValue("");
	await expect(rows(page).first()).toBeVisible();
});

test("finds a tax number typed with a prefix and spaces, also after a reload", async ({ page }) => {
	const taxNumber = newTaxNumber();
	const { name } = await addSupplier({ name: ownName("Büro"), taxNumber });
	await open(page, "/suppliers");
	const { number } = taxNumber;

	await searchField(page).fill(`de ${number.slice(0, 3)} ${number.slice(3, 6)}-${number.slice(6)}`);
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page)).toContainText(name);

	// Digits alone look like a number in the address.
	await searchField(page).fill(number);
	await expect(page).toHaveURL(new RegExp(number));
	await page.reload();
	await expect(rows(page)).toHaveCount(1);
	await expect(searchField(page)).toHaveValue(number);
});

test("goes through the pages", async ({ page }) => {
	const name = ownName("Hurt");
	const numbers = Array.from({ length: 21 }, (_, i) => String(i + 1).padStart(2, "0"));
	await Promise.all(numbers.map((number) => addSupplier({ name: `${name} ${number}` })));
	await open(page, `/suppliers?search=${encodeURIComponent(name)}`);

	await expect(rows(page)).toHaveCount(20);
	await page.getByRole("button", { name: "Next" }).click();
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page)).toContainText(`${name} 21`);
	await expect(page).toHaveURL(/page=2/);

	await page.getByLabel("Status").selectOption("Active");
	await expect(rows(page)).toHaveCount(20);
	await expect(page).not.toHaveURL(/page=/);
});

test("wrong filters in the address are left out", async ({ page }) => {
	const { name } = await addSupplier({ name: ownName("Biuro") });
	await open(page, `/suppliers?search=${encodeURIComponent(name)}&status=deleted&page=-3`);

	await expect(rows(page)).toHaveCount(1);
	await expect(page.getByLabel("Status")).toHaveValue("");
});

test("on a phone each supplier is a card", async ({ page }) => {
	await page.setViewportSize({ width: 360, height: 740 });
	const { name, taxNumber } = await addSupplier({ name: ownName("Biuro") });
	await open(page, `/suppliers?search=${encodeURIComponent(name)}`);

	const card = page.getByRole("list", { name: "Suppliers" }).getByRole("listitem");
	await expect(card).toHaveCount(1);
	for (const text of [name, `DE ${taxNumber.number}`, "Kraków, Poland", "Active"]) {
		await expect(card).toContainText(text);
	}
});

for (const role of ["sales", "warehouse", "finance"] as const) {
	test(`${role} has no access to the suppliers`, async ({ page }) => {
		await page.goto("/suppliers");
		await new SignInScreen(page).signIn(await addPerson(role));
		await expect(page.getByRole("heading", { level: 1 })).toHaveText(
			"You have no access to this page",
		);
	});
}
