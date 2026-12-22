import { randomInt, randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import type { Role } from "../../src/api/generated/models";
import { addPerson } from "../support/accounts";
import { addCustomer, changeCustomer, newTaxNumber } from "../support/customers";
import { addOrderInvoice } from "../support/invoices";
import { addOrder } from "../support/orders";
import { SignInScreen } from "../support/SignInScreen";

const berlin = { street: "Hafenstraße 12", postalCode: "10115", city: "Berlin" };
const address = { ...berlin, country: "DE" as const };

const ownName = () => `Büro ${randomUUID().slice(0, 8)}`;

const card = (page: Page) => {
	const window = page.getByRole("dialog", { name: "Confirm without VIES" });
	return {
		result: page
			.locator("dl > div")
			.filter({ has: page.getByRole("term").filter({ hasText: "EU VAT number" }) })
			.getByRole("definition"),
		confirm: page.getByRole("button", { name: "Confirm without VIES" }),
		window,
		note: window.getByLabel("How it was checked"),
		send: window.getByRole("button", { name: "Confirm number" }),
	};
};

async function open(page: Page, { id }: { id: string }, role: Role = "sales") {
	const person = await addPerson(role);
	await page.goto(`/customers/${id}`);
	await new SignInScreen(page).signIn(person);
	await expect(page.getByRole("region", { name: "Details" })).toBeVisible();
	return person;
}

/** An invoice that needs the number, so the API asks VIES about it. */
async function addDraft(customer: { id: string }) {
	return addOrderInvoice(await addOrder({ customer, deliveryAddress: address }));
}

test("confirms a number without VIES and shows who did it and how", async ({ page }) => {
	const customer = await addCustomer({ name: ownName(), address });
	const { result, confirm, window, note, send } = card(page);
	const person = await open(page, customer);
	await expect(result).toContainText("Not checked today");
	await confirm.click();
	await page.keyboard.press("Escape");
	await expect(confirm).toBeFocused();
	await confirm.click();
	await expect(window).toContainText(`DE ${customer.taxNumber?.number}`);
	await expect(note).toBeFocused();
	await send.click();
	await expect(window).toContainText("This field is required.");
	await note.fill("x".repeat(201));
	await send.click();
	await expect(note).toHaveAttribute("aria-invalid", "true");
	await expect(note).toBeFocused();

	await note.fill("Certificate of the tax office");
	await send.click();
	await expect(window).toHaveCount(0);
	await expect(result).toContainText("Valid today");
	await expect(result).toContainText(`Confirmed without VIES by ${person.name}`);
	await expect(result).toContainText("Certificate of the tax office");
	await expect(result.locator(":focus")).toHaveCount(1);
	await expect(confirm).toHaveCount(0);

	// The result is about the number and not about the customer.
	await changeCustomer(customer, { taxNumber: newTaxNumber() });
	await page.reload();
	await expect(result).toContainText("Not checked today");
});

test("a number that VIES refuses in the meantime cannot be confirmed", async ({ page }) => {
	test.slow();
	const number = `${randomInt(1e7, 1e8)}6`;
	const customer = await addCustomer({
		name: ownName(),
		address,
		taxNumber: { country: "DE", number },
	});
	const { result, confirm, window, note, send } = card(page);
	await open(page, customer);
	await confirm.click();
	await note.fill("Certificate");
	await addDraft(customer);
	const other = await page.context().newPage();
	await expect(async () => {
		await other.goto(`/customers/${customer.id}`);
		await expect(card(other).result).toContainText("Not valid", { timeout: 1_000 });
	}).toPass({ timeout: 40_000 });
	await expect(card(other).result).toContainText("Checked in VIES");
	await expect(card(other).confirm).toHaveCount(0);

	await send.click();
	await expect(window).toHaveCount(0);
	await expect(result).toContainText("Not valid");
	await expect(result).toContainText("Checked in VIES");
});

test("somebody changes the customer while the window is open", async ({ page }) => {
	const customer = await addCustomer({ name: ownName(), address });
	const { result, confirm, window, note, send } = card(page);
	await open(page, customer);
	await confirm.click();
	await note.fill("Certificate");
	await changeCustomer(customer, { phone: "12 345" });
	await send.click();
	await expect(window.getByRole("alert")).toContainText("in the meantime");
	await window.getByRole("button", { name: "Load current data" }).click();
	await expect(window.getByRole("alert")).toHaveCount(0);
	await expect(note).toHaveValue("Certificate");
	await send.click();
	await expect(result).toContainText("Valid today");
});

test("finance sees the result but cannot confirm", async ({ page }) => {
	const customer = await addCustomer({ name: ownName(), address });
	const { result, confirm } = card(page);
	await open(page, customer, "finance");
	await expect(result).toContainText("Not checked today");
	await expect(confirm).toHaveCount(0);
});

test("says nothing about numbers that need no check", async ({ page }) => {
	const swiss = { country: "CH" as const, number: "CHE123456788" };
	const customers = [
		await addCustomer({ name: ownName(), kind: "person", address }),
		await addCustomer({ name: ownName(), taxNumber: swiss }),
	];
	await open(page, customers[0] ?? { id: "" });
	for (const { id, name } of customers) {
		await page.goto(`/customers/${id}`);
		await expect(page.getByRole("heading", { level: 1 })).toHaveText(name);
		await expect(page.getByText("EU VAT number")).toHaveCount(0);
	}
});
