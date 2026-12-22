import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import type { Role } from "../../src/api/generated/models";
import { addPerson } from "../support/accounts";
import { addCustomer, newTaxNumber } from "../support/customers";
import { SignInScreen } from "../support/SignInScreen";

const ownName = (name: string) => `${name} ${randomUUID().slice(0, 8)}`;

const rows = (page: Page) => page.getByRole("table", { name: "Customers" }).locator("tbody tr");
const opener = (page: Page) => page.getByRole("button", { name: "New customer" });

const window = (page: Page) => {
	const dialog = page.getByRole("dialog", { name: "New customer" });
	return {
		dialog,
		kind: dialog.getByLabel("Kind"),
		name: dialog.getByLabel("Name"),
		taxCountry: dialog.getByLabel("Tax country"),
		taxNumber: dialog.getByLabel("Tax number"),
		street: dialog.getByLabel("Street"),
		postalCode: dialog.getByLabel("Postal code"),
		city: dialog.getByLabel("City"),
		country: dialog.getByLabel("Country", { exact: true }),
		email: dialog.getByLabel("E-mail"),
		phone: dialog.getByLabel("Phone"),
		create: dialog.getByRole("button", { name: "Create customer" }),
	};
};

async function open(page: Page, role: Role) {
	await page.goto("/customers");
	await new SignInScreen(page).signIn(await addPerson(role));
	await expect(page.getByRole("heading", { level: 1 })).toHaveText("Customers");
}

test("a salesperson adds a company from Germany", async ({ page }) => {
	await page.setViewportSize({ width: 1440, height: 760 });
	const customer = ownName("Müller Büro GmbH");
	const { number } = newTaxNumber();
	const { dialog, taxCountry, country, ...fields } = window(page);
	await open(page, "sales");
	await opener(page).click();
	await expect(fields.name).toBeFocused();

	await fields.name.fill(customer);
	await fields.street.fill("Hauptstraße 1");
	await fields.postalCode.fill("10115");
	await fields.city.fill("Berlin");
	// The country of the tax number follows the address.
	await expect(taxCountry).toHaveValue("PL");
	await country.selectOption("Germany");
	await expect(taxCountry).toHaveValue("DE");
	await fields.taxNumber.fill(`de ${number.slice(0, 3)} ${number.slice(3)}`);
	await fields.email.fill("biuro@example.com");
	await fields.phone.fill("+49 30 123456");
	await fields.create.click();

	await expect(dialog).toHaveCount(0);
	await expect(page.getByText(`The customer ${customer} has been created.`)).toBeVisible();
	await expect(page.getByRole("status").getByRole("link", { name: customer })).toBeVisible();
	await page.getByRole("searchbox").fill(customer);
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page).getByRole("cell")).toHaveText([
		customer,
		"Company",
		`DE ${number}`,
		"Berlin",
		"Germany",
		"Active",
	]);
});

test("a person has no tax number, and a change of the kind does not lose it", async ({ page }) => {
	const customer = ownName("Jan Nowak");
	const { dialog, kind, name, taxNumber, taxCountry, ...fields } = window(page);
	await open(page, "sales");
	await opener(page).click();

	await taxNumber.fill("123-456-32-18");
	await kind.selectOption("Person");
	await expect(taxNumber).toHaveCount(0);
	await expect(taxCountry).toHaveCount(0);
	await kind.selectOption("Company");
	await expect(taxNumber).toHaveValue("123-456-32-18");

	await kind.selectOption("Person");
	await fields.create.click();
	await expect(dialog.getByText("This field is required.")).toHaveCount(4);
	await expect(name).toBeFocused();
	await name.fill(customer);
	await fields.create.click();
	// The hidden field does not stand in the way of the focus.
	await expect(fields.street).toBeFocused();
	await fields.street.fill("Długa 1");
	await fields.postalCode.fill("30-001");
	await fields.city.fill("Kraków");
	await fields.create.click();

	await expect(dialog).toHaveCount(0);
	await page.getByRole("searchbox").fill(customer);
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page)).toContainText("Person");
});

test("the tax number keeps the country chosen for it", async ({ page }) => {
	const { taxCountry, taxNumber, country } = window(page);
	await open(page, "sales");
	await opener(page).click();

	await taxCountry.selectOption("Belgium");
	await country.selectOption("Germany");
	await expect(taxCountry).toHaveValue("BE");

	await taxCountry.selectOption("Germany");
	await taxNumber.fill("123456789");
	await country.selectOption("France");
	await expect(taxCountry).toHaveValue("DE");
});

test("the favorite countries are at the top", async ({ page }) => {
	const { taxCountry, country } = window(page);
	await open(page, "sales");
	await opener(page).click();

	for (const field of [country, taxCountry]) {
		await expect(field.locator("optgroup[label=Favorites] option")).toHaveText([
			"Poland",
			"Belgium",
			"Germany",
			"Italy",
			"France",
		]);
	}
});

test("shows each refusal at its field and keeps what was typed", async ({ page }) => {
	const taken = await addCustomer({ name: ownName("Biuro") });
	const { dialog, name, taxCountry, taxNumber, create, ...fields } = window(page);
	await open(page, "sales");
	await opener(page).click();

	await create.click();
	await expect(dialog.getByText("This field is required.")).toHaveCount(4);
	await expect(taxNumber).toHaveAccessibleDescription(/A company needs a tax number\.$/);
	await expect(name).toBeFocused();

	await name.fill("Biuro");
	await taxNumber.fill("1234563217");
	await fields.street.fill("Długa 1");
	await fields.postalCode.fill("30001");
	await fields.city.fill("Kraków");
	await fields.email.fill("biuro");
	await fields.phone.fill("ext. 6");
	await create.click();
	await expect(taxNumber).toHaveAccessibleDescription(/not a valid tax number/);
	await expect(taxNumber).toBeFocused();
	for (const field of [fields.postalCode, fields.email, fields.phone]) {
		await expect(field).toHaveAccessibleDescription(/This value has a wrong format\.$/);
	}

	await taxCountry.selectOption("Germany");
	await taxNumber.fill(taken.taxNumber?.number ?? "");
	await fields.postalCode.fill("30-001");
	await fields.email.fill("");
	await fields.phone.fill("");
	await create.click();
	await expect(taxNumber).toHaveAccessibleDescription(
		/Another customer already has this tax number\.$/,
	);
	await expect(taxNumber).toBeFocused();
	await expect(name).toHaveValue("Biuro");
});

test("finance cannot add a customer", async ({ page }) => {
	await open(page, "finance");
	await expect(page.getByRole("searchbox")).toBeVisible();
	await expect(opener(page)).toHaveCount(0);
});
