import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import { addPerson } from "../support/accounts";
import { newTaxNumber } from "../support/customers";
import { SignInScreen } from "../support/SignInScreen";
import { addSupplier } from "../support/suppliers";

const ownName = (name: string) => `${name} ${randomUUID().slice(0, 8)}`;

const rows = (page: Page) => page.getByRole("table", { name: "Suppliers" }).locator("tbody tr");
const opener = (page: Page) => page.getByRole("button", { name: "New supplier" });

const window = (page: Page) => {
	const dialog = page.getByRole("dialog", { name: "New supplier" });
	return {
		dialog,
		name: dialog.getByLabel("Name"),
		taxCountry: dialog.getByLabel("Tax country"),
		taxNumber: dialog.getByLabel("Tax number"),
		street: dialog.getByLabel("Street"),
		postalCode: dialog.getByLabel("Postal code"),
		city: dialog.getByLabel("City"),
		country: dialog.getByLabel("Country", { exact: true }),
		email: dialog.getByLabel("E-mail"),
		phone: dialog.getByLabel("Phone"),
		create: dialog.getByRole("button", { name: "Create supplier" }),
	};
};

async function open(page: Page) {
	await page.goto("/suppliers");
	await new SignInScreen(page).signIn(await addPerson("purchasing"));
	await expect(page.getByRole("heading", { level: 1 })).toHaveText("Suppliers");
}

test("a buyer adds a company from Germany", async ({ page }) => {
	await page.setViewportSize({ width: 1440, height: 760 });
	const supplier = ownName("Müller Büro GmbH");
	const { number } = newTaxNumber();
	const { dialog, taxCountry, country, ...fields } = window(page);
	await open(page);
	await opener(page).click();
	await expect(fields.name).toBeFocused();

	await fields.name.fill(supplier);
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
	await expect(page.getByText(`The supplier ${supplier} has been created.`)).toBeVisible();
	await expect(page.getByRole("status").getByRole("link", { name: supplier })).toBeVisible();
	await page.getByRole("searchbox").fill(supplier);
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page).getByRole("cell")).toHaveText([
		supplier,
		`DE ${number}`,
		"Berlin",
		"Germany",
		"Active",
	]);
});

test("the tax number keeps the country chosen for it", async ({ page }) => {
	const { taxCountry, taxNumber, country } = window(page);
	await open(page);
	await opener(page).click();

	await taxCountry.selectOption("Belgium");
	await country.selectOption("Germany");
	await expect(taxCountry).toHaveValue("BE");

	await taxCountry.selectOption("Germany");
	await taxNumber.fill("123456789");
	await country.selectOption("France");
	await expect(taxCountry).toHaveValue("DE");
});

test("shows each refusal at its field and keeps what was typed", async ({ page }) => {
	const taken = await addSupplier({ name: ownName("Biuro") });
	const { dialog, name, taxCountry, taxNumber, create, ...fields } = window(page);
	await open(page);
	await opener(page).click();

	await create.click();
	await expect(dialog.getByText("This field is required.")).toHaveCount(5);
	await expect(taxNumber).toHaveAccessibleDescription(/This field is required\.$/);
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
	await taxNumber.fill(taken.taxNumber.number);
	await fields.postalCode.fill("30-001");
	await fields.email.fill("");
	await fields.phone.fill("");
	await create.click();
	await expect(taxNumber).toHaveAccessibleDescription(
		/Another supplier already has this tax number\.$/,
	);
	await expect(taxNumber).toBeFocused();
	await expect(name).toHaveValue("Biuro");
});
