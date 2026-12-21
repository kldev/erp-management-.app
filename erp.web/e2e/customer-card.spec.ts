import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import type { Role } from "../src/api/generated/models";
import { addPerson } from "./accounts";
import { addCustomer, changeCustomer, newTaxNumber } from "./customers";
import { SignInScreen } from "./SignInScreen";

const ownName = (name: string) => `${name} ${randomUUID().slice(0, 8)}`;

const card = (page: Page) => ({
	heading: page.getByRole("heading", { level: 1 }),
	kind: page.getByRole("combobox", { name: "Kind" }),
	name: page.getByRole("textbox", { name: "Name" }),
	taxCountry: page.getByRole("combobox", { name: "Tax country" }),
	taxNumber: page.getByRole("textbox", { name: "Tax number" }),
	street: page.getByRole("textbox", { name: "Street" }),
	postalCode: page.getByRole("textbox", { name: "Postal code" }),
	city: page.getByRole("textbox", { name: "City" }),
	country: page.getByRole("combobox", { name: "Country", exact: true }),
	email: page.getByRole("textbox", { name: "E-mail" }),
	save: page.getByRole("button", { name: "Save details" }),
	saved: page.getByText("Saved", { exact: true }),
	deactivate: page.getByRole("button", { name: "Deactivate customer" }),
	activate: page.getByRole("button", { name: "Activate customer" }),
	load: page.getByRole("button", { name: "Load current data" }),
});

async function open(page: Page, address: string, role: Role = "sales") {
	await page.goto(address);
	await new SignInScreen(page).signIn(await addPerson(role));
	// Not a heading: the sign-in page has one too.
	await expect(page.locator("#content")).toBeVisible();
}

test("opens from the list, changes the address and goes back to the same list", async ({
	page,
}) => {
	const office = await addCustomer({ name: ownName("Biuro") });
	const { heading, street, postalCode, city, country, taxCountry, save, saved } = card(page);
	await open(page, `/customers?search=${encodeURIComponent(office.name)}`);
	await page.getByRole("link", { name: office.name }).click();
	await expect(heading).toHaveText(office.name);
	await expect(page.getByRole("navigation", { name: "Path" })).toHaveText(
		`SalesCustomers${office.name}`,
	);
	await expect(city).toHaveValue("Kraków");
	await expect(save).toBeDisabled();

	await street.fill(" Rue Neuve 1 ");
	await postalCode.fill("1000");
	await city.fill("Bruxelles");
	await country.selectOption("Belgium");
	// The number is already there, so its country stays.
	await expect(taxCountry).toHaveValue("DE");
	await save.click();
	await expect(saved).toBeVisible();
	await expect(street).toHaveValue("Rue Neuve 1");
	await expect(save).toBeDisabled();

	// The next change goes with the new version.
	await city.fill("Brussel");
	await expect(saved).toHaveCount(0);
	await city.press("Enter");
	await expect(saved).toBeVisible();
	await page.reload();
	await expect(city).toHaveValue("Brussel");
	await expect(country).toHaveValue("BE");

	await page.goBack();
	await expect(page).toHaveURL(/search=/);
	await expect(page.getByRole("cell", { name: "Brussel" })).toBeVisible();
});

test("a person becomes a company and back", async ({ page }) => {
	const customer = await addCustomer({ name: ownName("Jan Nowak"), kind: "person" });
	const { number } = newTaxNumber();
	const { kind, taxCountry, taxNumber, save, saved } = card(page);
	await open(page, `/customers/${customer.id}`);
	await expect(taxNumber).toHaveCount(0);

	await kind.selectOption("Company");
	await expect(taxCountry).toHaveValue("PL");
	await taxCountry.selectOption("Germany");
	await taxNumber.fill(`DE ${number.slice(0, 4)}-${number.slice(4)}`);
	await save.click();
	await expect(saved).toBeVisible();
	// The saved number, not the typed one.
	await expect(taxNumber).toHaveValue(number);
	await expect(save).toBeDisabled();

	await kind.selectOption("Person");
	await save.click();
	await expect(saved).toBeVisible();
	await page.reload();
	await expect(kind).toHaveValue("person");
	await kind.selectOption("Company");
	await expect(taxNumber).toHaveValue("");
});

test("the status and the details save on their own", async ({ page }) => {
	const office = await addCustomer({ name: ownName("Biuro") });
	const { email, save, saved, deactivate, activate, load } = card(page);
	await open(page, `/customers/${office.id}`);
	await email.fill("biuro@example.com");
	await deactivate.click();
	await expect(activate).toBeEnabled();
	await expect(activate).toBeFocused();
	await expect(page.getByText("Inactive", { exact: true })).toHaveCount(2);
	await expect(email).toHaveValue("biuro@example.com");

	await save.click();
	await expect(saved).toBeVisible();
	await activate.click();
	await expect(deactivate).toBeEnabled();
	await expect(load).toHaveCount(0);
	await page.reload();
	await expect(email).toHaveValue("biuro@example.com");
	await expect(deactivate).toBeVisible();
});

test("shows refusals at the fields", async ({ page }) => {
	const taken = await addCustomer({ name: ownName("Biuro") });
	const office = await addCustomer({ name: ownName("Biuro") });
	const { name, taxNumber, email, save, saved } = card(page);
	await open(page, `/customers/${office.id}`);

	await name.fill(" ");
	await taxNumber.fill("");
	await save.click();
	await expect(name).toHaveAccessibleDescription(/This field is required\.$/);
	await expect(taxNumber).toHaveAccessibleDescription(/A company needs a tax number\.$/);
	await expect(name).toBeFocused();

	await name.fill("Biuro");
	await taxNumber.fill(taken.taxNumber?.number ?? "");
	await save.click();
	await expect(taxNumber).toHaveAccessibleDescription(/already has this tax number\.$/);
	await expect(taxNumber).toBeFocused();

	await taxNumber.fill(office.taxNumber?.number ?? "");
	await email.fill("biuro");
	await save.click();
	await expect(email).toHaveAccessibleDescription(/wrong format\.$/);
	await expect(name).toHaveValue("Biuro");
	await email.fill("");
	await save.click();
	await expect(saved).toBeVisible();
});

test("two people change the customer from the same version", async ({ page }) => {
	const office = await addCustomer({ name: ownName("Biuro") });
	const { city, email, save, saved, load, deactivate, activate } = card(page);
	await open(page, `/customers/${office.id}`);
	await city.fill("Gdańsk");
	await changeCustomer(office, { email: "nowy@example.com" });
	await save.click();

	await expect(page.getByRole("alert")).toContainText("What you entered is still here.");
	await expect(city).toHaveValue("Gdańsk");
	await load.click();
	await expect(page.getByRole("alert")).toHaveCount(0);
	await expect(city).toHaveValue("Kraków");
	await expect(email).toHaveValue("nowy@example.com");
	await city.fill("Gdańsk");
	await save.click();
	await expect(saved).toBeVisible();

	await changeCustomer(office, { phone: "12 345" });
	await deactivate.click();
	await expect(page.getByRole("alert")).toContainText("check it before you try again");
	await load.click();
	await deactivate.click();
	await expect(activate).toBeEnabled();
});

test("finance sees the same data and cannot change it", async ({ page }) => {
	const name = ownName("Büro");
	const { id, taxNumber } = await addCustomer({
		name,
		address: { street: "Hauptstraße 1", postalCode: "10115", city: "Berlin", country: "DE" },
		phone: "+49 30 123456",
		inactive: true,
	});
	await open(page, `/customers/${id}`, "finance");

	const content = page.getByRole("main");
	await expect(content.getByRole("term")).toHaveText([
		"Kind",
		"Name",
		"Tax number",
		"Address",
		"E-mail",
		"Phone",
	]);
	await expect(content.getByRole("definition")).toHaveText([
		"Company",
		name,
		`DE ${taxNumber?.number}`,
		/Hauptstraße 1\s*10115 Berlin\s*Germany/,
		"–",
		"+49 30 123456",
	]);
	await expect(content.getByText("Inactive", { exact: true })).toBeVisible();
	await expect(content.locator("button, input, select, textarea")).toHaveCount(0);
});

test("the warehouse has no access to a customer", async ({ page }) => {
	const { id, name } = await addCustomer({ name: ownName("Biuro") });
	await open(page, `/customers/${id}`, "warehouse");

	await expect(card(page).heading).toHaveText("You have no access to this page");
	await expect(page.getByText(name)).toHaveCount(0);
});

test("a customer that does not exist is not found", async ({ page }) => {
	const missing = [randomUUID(), "not-an-identifier", "..%2Faccounts"];
	await open(page, `/customers/${missing[0]}`);
	for (const id of missing) {
		const answer = await page.goto(`/customers/${id}`);
		expect(answer?.status(), id).toBe(404);
		await expect(card(page).heading).toHaveText("Page not found");
	}
});
