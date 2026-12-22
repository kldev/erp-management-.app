import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import type { Role } from "../../src/api/generated/models";
import { addPerson } from "../support/accounts";
import { addCustomer, changeCustomer, newTaxNumber } from "../support/customers";
import { SignInScreen } from "../support/SignInScreen";

const ownName = (name: string) => `${name} ${randomUUID().slice(0, 8)}`;

const card = (page: Page) => ({
	heading: page.getByRole("heading", { level: 1 }),
	details: page.getByRole("region", { name: "Details" }),
	value: (name: string) =>
		page
			.locator("dl > div")
			.filter({ has: page.getByRole("term").filter({ hasText: name }) })
			.getByRole("definition"),
	deactivate: page.getByRole("button", { name: "Deactivate customer" }),
	activate: page.getByRole("button", { name: "Activate customer" }),
	load: page.getByRole("button", { name: "Load current data" }),
});

/** The button and the window of one part. */
const part = (page: Page, name: "details" | "address" | "e-mail" | "phone") => {
	const window = page.getByRole("dialog", { name: `Change ${name}` });
	return {
		change: page.getByRole("button", { name: `Change ${name}` }),
		window,
		field: (label: string) => window.getByLabel(label, { exact: true }),
		save: window.getByRole("button", { name: "Save", exact: true }),
		load: window.getByRole("button", { name: "Load current data" }),
	};
};

/** What the browser sends with the next change. */
async function sentBy(page: Page, act: () => Promise<void>) {
	const sent = page.waitForRequest((request) => request.method() === "POST");
	await act();
	return (await sent).postData();
}

async function open(page: Page, address: string, role: Role = "sales") {
	await page.goto(address);
	await new SignInScreen(page).signIn(await addPerson(role));
	// Not a heading: the sign-in page has one too.
	await expect(page.locator("#content")).toBeVisible();
}

test("opens from the list, changes the address and goes back to the same list", async ({
	page,
}) => {
	const office = await addCustomer({ name: ownName("Biuro"), phone: "12 345" });
	const { heading, value } = card(page);
	const { change, window, field, save } = part(page, "address");
	await open(page, `/customers?search=${encodeURIComponent(office.name)}`);
	await page.getByRole("link", { name: office.name }).click();
	await expect(heading).toHaveText(office.name);
	await expect(page.getByRole("navigation", { name: "Path" })).toHaveText(
		`SalesCustomers${office.name}`,
	);
	await expect(page.getByRole("main").locator("input, select, textarea")).toHaveCount(0);

	await change.click();
	await expect(field("Street")).toBeFocused();
	await expect(field("City")).toHaveValue("Kraków");
	await field("Street").fill(" Rue Neuve 1 ");
	await field("Postal code").fill("1000");
	await field("City").fill("Bruxelles");
	await field("Country").selectOption("Belgium");
	const body = await sentBy(page, () => save.click());
	expect(body).toContain("Bruxelles");
	expect(body, "only the address is sent").not.toContain(office.name);
	expect(body, "only the address is sent").not.toContain("12 345");
	await expect(window).toHaveCount(0);
	await expect(change).toBeFocused();
	await expect(value("Address")).toHaveText(/Rue Neuve 1\s*1000 Bruxelles\s*Belgium/);
	await expect(page.getByText("The address has been changed.")).toBeVisible();
	// The number was already there, so its country stays.
	await expect(value("Tax number")).toHaveText(`DE ${office.taxNumber?.number}`);

	// The next change goes with the new version.
	await change.click();
	await field("City").fill("Brussel");
	await field("City").press("Enter");
	await expect(window).toHaveCount(0);
	await page.reload();
	await expect(value("Address")).toContainText("Brussel");

	await page.goBack();
	await expect(page).toHaveURL(/search=/);
	await expect(page.getByRole("cell", { name: "Brussel" })).toBeVisible();
});

test("a person becomes a company and back", async ({ page }) => {
	const customer = await addCustomer({
		name: ownName("Jan Nowak"),
		kind: "person",
		email: "jan@example.com",
	});
	const { number } = newTaxNumber();
	const company = ownName("Büro");
	const { heading, value } = card(page);
	const { change, window, field, save } = part(page, "details");
	await open(page, `/customers/${customer.id}`);
	await change.click();
	await expect(field("Name")).toBeFocused();
	await expect(field("Tax number")).toHaveCount(0);

	await field("Kind").selectOption("Company");
	await expect(field("Tax country")).toHaveValue("PL");
	await field("Tax country").selectOption("Germany");
	await field("Tax number").fill(`DE ${number.slice(0, 4)}-${number.slice(4)}`);
	await field("Name").fill(company);
	const body = await sentBy(page, () => save.click());
	expect(body).toContain(company);
	expect(body, "only the details are sent").not.toContain("jan@example.com");
	expect(body, "only the details are sent").not.toContain("Kraków");
	await expect(window).toHaveCount(0);
	await expect(change).toBeFocused();
	await expect(heading).toHaveText(company);
	await expect(page.getByText("The details have been changed.")).toBeVisible();
	await expect(value("Kind")).toHaveText("Company");
	await expect(value("Tax number")).toHaveText(`DE ${number}`);

	await change.click();
	// The saved number, not the typed one.
	await expect(field("Tax number")).toHaveValue(number);
	await field("Kind").selectOption("Person");
	await save.click();
	await expect(window).toHaveCount(0);
	await expect(value("Tax number")).toHaveText("–");
	await change.click();
	await field("Kind").selectOption("Company");
	await expect(field("Tax number")).toHaveValue("");
});

test("the e-mail and the phone change in windows of their own", async ({ page }) => {
	const office = await addCustomer({ name: ownName("Biuro"), phone: "12 345" });
	const { value } = card(page);
	const email = part(page, "e-mail");
	const phone = part(page, "phone");
	await open(page, `/customers/${office.id}`);

	await email.change.click();
	await expect(email.field("E-mail")).toBeFocused();
	await email.field("E-mail").fill(" biuro@example.com ");
	const body = await sentBy(page, () => email.save.click());
	expect(body).toContain("biuro@example.com");
	expect(body, "only the e-mail is sent").not.toContain(office.name);
	expect(body, "only the e-mail is sent").not.toContain("12 345");
	await expect(email.window).toHaveCount(0);
	await expect(email.change).toBeFocused();
	await expect(value("E-mail")).toHaveText("biuro@example.com");
	await expect(page.getByText("The e-mail has been changed.")).toBeVisible();

	await phone.change.click();
	await expect(phone.field("Phone")).toHaveValue("12 345");
	await phone.field("Phone").fill("");
	expect(await sentBy(page, () => phone.save.click())).not.toContain("biuro@example.com");
	await expect(phone.window).toHaveCount(0);
	await expect(value("Phone")).toHaveText("–");
	await expect(page.getByText("The phone has been changed.")).toBeVisible();

	// The same text again changes nothing.
	await email.change.click();
	await email.save.click();
	await expect(email.window).toHaveCount(0);
	await expect(page.getByText("has been changed")).toHaveCount(0);
});

test("the status changes without a window", async ({ page }) => {
	const office = await addCustomer({ name: ownName("Biuro") });
	const { value, deactivate, activate } = card(page);
	const { change, field, save, window } = part(page, "phone");
	await open(page, `/customers/${office.id}`);
	await deactivate.click();
	await expect(activate).toBeEnabled();
	await expect(activate).toBeFocused();
	await expect(page.getByText("Inactive", { exact: true })).toHaveCount(2);

	// An inactive customer can be changed too, with the new version.
	await change.click();
	await field("Phone").fill("12 345");
	await save.click();
	await expect(window).toHaveCount(0);
	await expect(value("Phone")).toHaveText("12 345");
	await activate.click();
	await expect(deactivate).toBeEnabled();
	await page.reload();
	await expect(deactivate).toBeVisible();
	await expect(value("Phone")).toHaveText("12 345");
});

test("shows refusals at the fields", async ({ page }) => {
	const taken = await addCustomer({ name: ownName("Biuro") });
	const office = await addCustomer({ name: ownName("Biuro") });
	const required = /This field is required\.$/;
	await open(page, `/customers/${office.id}`);

	const details = part(page, "details");
	const name = details.field("Name");
	const taxNumber = details.field("Tax number");
	await details.change.click();
	await name.fill(" ");
	await taxNumber.fill("");
	await details.save.click();
	await expect(name).toHaveAccessibleDescription(required);
	await expect(taxNumber).toHaveAccessibleDescription(/A company needs a tax number\.$/);
	await expect(name).toBeFocused();
	await name.fill("Biuro");
	await taxNumber.fill(taken.taxNumber?.number ?? "");
	await details.save.click();
	await expect(taxNumber).toHaveAccessibleDescription(/already has this tax number\.$/);
	await expect(taxNumber).toBeFocused();
	await expect(name).toHaveValue("Biuro");
	await taxNumber.fill(office.taxNumber?.number ?? "");
	await details.save.click();
	await expect(details.window).toHaveCount(0);
	await expect(card(page).heading).toHaveText("Biuro");

	const address = part(page, "address");
	const street = address.field("Street");
	const postalCode = address.field("Postal code");
	await address.change.click();
	await address.field("City").fill(" ");
	await street.fill("");
	await address.save.click();
	await expect(street).toHaveAccessibleDescription(required);
	await expect(address.field("City")).toHaveAccessibleDescription(required);
	await expect(street).toBeFocused();
	await street.fill("Długa 2");
	await address.field("City").fill("Gdańsk");
	await postalCode.fill("80001");
	await address.save.click();
	await expect(postalCode).toHaveAccessibleDescription(/wrong format\.$/);
	await expect(postalCode).toBeFocused();
	await postalCode.fill("80-001");
	await address.save.click();
	await expect(address.window).toHaveCount(0);

	const phone = part(page, "phone");
	await phone.change.click();
	await phone.field("Phone").fill("ext. 6");
	await phone.save.click();
	await expect(phone.field("Phone")).toHaveAccessibleDescription(/wrong format\.$/);
	await expect(phone.field("Phone")).toBeFocused();
});

test("closing a window asks about the typed text", async ({ page }) => {
	const office = await addCustomer({ name: ownName("Biuro"), email: "biuro@example.com" });
	const { change, window, field, save } = part(page, "e-mail");
	const email = field("E-mail");
	await open(page, `/customers/${office.id}`);
	await change.click();
	await email.fill("biuro");
	await save.click();
	await expect(email).toHaveAccessibleDescription(/wrong format\.$/);
	await expect(email).toBeFocused();

	await page.keyboard.press("Escape");
	await page.getByRole("button", { name: "Discard" }).click();
	await expect(window).toHaveCount(0);
	await expect(change).toBeFocused();
	await expect(card(page).value("E-mail")).toHaveText("biuro@example.com");
	await change.click();
	await expect(email).toHaveValue("biuro@example.com");
	await expect(email).not.toHaveAttribute("aria-invalid", "true");
});

for (const { name, label, before, typed, shown } of [
	{ name: "details", label: "Name", before: null, typed: "My name", shown: "Name" },
	{ name: "address", label: "City", before: "Kraków", typed: "Gdańsk", shown: "Address" },
	{ name: "e-mail", label: "E-mail", before: "", typed: "moje@example.com", shown: "E-mail" },
] as const) {
	test(`somebody changes the customer while the window of the ${name} is open`, async ({
		page,
	}) => {
		const office = await addCustomer({ name: ownName("Biuro") });
		const { change, window, field, save, load } = part(page, name);
		const { value } = card(page);
		await open(page, `/customers/${office.id}`);
		await change.click();
		await field(label).fill(typed);
		await changeCustomer(office, { phone: "12 345" });
		await save.click();

		await expect(window.getByRole("alert")).toContainText("What you entered is still here.");
		await expect(field(label)).toHaveValue(typed);
		await load.click();
		await expect(window.getByRole("alert")).toHaveCount(0);
		await expect(field(label)).toHaveValue(before ?? office.name);
		await expect(window.locator("input").first()).toBeFocused();
		await field(label).fill(typed);
		await save.click();
		await expect(window).toHaveCount(0);
		await expect(value(shown)).toContainText(typed);
		await expect(value("Phone")).toHaveText("12 345");
	});
}

test("a change that came to the page in the background is not overwritten either", async ({
	page,
}) => {
	const office = await addCustomer({ name: ownName("Biuro") });
	const { change, window, field, save } = part(page, "phone");
	await open(page, `/customers/${office.id}`);
	await change.click();
	await field("Phone").fill("99 999");
	await changeCustomer(office, { phone: "12 345" });
	// The page reads the data again when the person comes back to it.
	await expect(async () => {
		await page.evaluate(() =>
			document.dispatchEvent(new Event("visibilitychange", { bubbles: true })),
		);
		await expect(page.getByText("12 345")).toBeVisible({ timeout: 500 });
	}).toPass();
	await save.click();
	await expect(window.getByRole("alert")).toContainText("What you entered is still here.");
});

test("a change of the status from an old version is refused", async ({ page }) => {
	const office = await addCustomer({ name: ownName("Biuro") });
	const { value, deactivate, activate, load } = card(page);
	await open(page, `/customers/${office.id}`);
	await expect(deactivate).toBeVisible();
	await changeCustomer(office, { phone: "12 345" });
	await deactivate.click();
	await expect(page.getByRole("alert")).toContainText("check it before you try again");
	await load.click();
	await expect(page.getByRole("alert")).toHaveCount(0);
	await expect(value("Phone")).toHaveText("12 345");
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
		"EU VAT number",
		"Address",
		"E-mail",
		"Phone",
	]);
	await expect(content.getByRole("definition")).toHaveText([
		"Company",
		name,
		`DE ${taxNumber?.number}`,
		/^Not checked today/,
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
