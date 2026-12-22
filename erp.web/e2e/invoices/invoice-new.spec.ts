import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import type { Role } from "../../src/api/generated/models";
import { addPerson, send, signIn } from "../support/accounts";
import { addCustomer } from "../support/customers";
import {
	addInvoice,
	addOrderInvoice,
	changeDueDate,
	dayFromToday,
	dayText,
	moveInvoice,
} from "../support/invoices";
import { addOrder } from "../support/orders";
import { SignInScreen } from "../support/SignInScreen";
import { ADMIN } from "../support/settings";

const ownName = (name: string) => `${name} ${randomUUID().slice(0, 8)}`;

const form = (page: Page) => ({
	heading: page.locator("h1"),
	customer: page.getByRole("combobox", { name: "Customer" }),
	currency: page.getByRole("combobox", { name: "Currency" }),
	// A closed list of the browser has options too.
	option: page.getByRole("listbox").getByRole("option"),
	due: page.getByRole("textbox", { name: "Due date" }),
	lines: page.getByRole("list", { name: "Lines" }).getByRole("listitem"),
	name: (line: number) => page.getByRole("textbox", { name: `Name of line ${line}` }),
	category: (line: number) => page.getByRole("combobox", { name: `VAT category of line ${line}` }),
	quantity: (line: number) => page.getByRole("textbox", { name: `Quantity of line ${line}` }),
	price: (line: number) => page.getByRole("textbox", { name: `Net unit price of line ${line}` }),
	add: page.getByRole("button", { name: "Add line" }),
	totals: page.getByRole("status").filter({ hasText: "Gross" }),
	create: page.getByRole("button", { name: "Create draft" }),
	save: page.getByRole("button", { name: "Save" }),
	question: page.getByRole("alertdialog"),
	alert: page.getByRole("alert"),
});

async function open(page: Page, address = "/invoices/new", role: Role = "finance") {
	await page.goto(address);
	await new SignInScreen(page).signIn(await addPerson(role));
	await expect(page.getByRole("navigation", { name: "Main" })).toBeVisible();
}

async function fillLine(page: Page, line: number, name: string, quantity: string, price: string) {
	const fields = form(page);
	await fields.name(line).fill(name);
	await fields.quantity(line).fill(quantity);
	await fields.price(line).fill(price);
}

test("makes an invoice for services with two VAT rates", async ({ page }) => {
	const customer = await addCustomer({ name: ownName("Hotel") });
	const fields = form(page);
	const { heading, option, due, lines, name, category, add, totals, create } = fields;
	await open(page, "/invoices");
	await page.getByRole("link", { name: "New invoice" }).click();
	await expect(heading).toHaveText("New invoice");
	await expect(due).toHaveValue(dayText(dayFromToday(14)));
	await expect(lines).toHaveCount(1);

	await fields.customer.fill(customer.name);
	await option.click();
	await fillLine(page, 1, "Montaż mebli", "1", "450");
	await expect(totals).toHaveText(/Net 450\.00 PLN\s*VAT 103\.50 PLN\s*Gross 553\.50 PLN/);
	await add.click();
	await expect(name(2)).toBeFocused();
	await expect(totals).toHaveText(/Net –\s*VAT –\s*Gross –/);
	await fillLine(page, 2, "Dojazd", "2", "450,00");
	await category(2).selectOption("Reduced");
	await expect(lines.nth(1)).toContainText("972.00 PLN");
	await expect(totals).toHaveText(/Net 1,350\.00 PLN\s*VAT 175\.50 PLN\s*Gross 1,525\.50 PLN/);
	await due.fill("16/1/2099");
	await create.click();

	await expect(heading).toHaveText("Draft invoice");
	await expect(page.getByText("16 Jan 2099")).toBeVisible();
	const vat = page.getByRole("table", { name: "VAT summary" }).locator("tbody tr");
	await expect(vat.last()).toHaveText("Total1,350.00 PLN175.50 PLN1,525.50 PLN");
	// The way back leads to the list and not to an empty form.
	await page.goBack();
	await expect(heading).toHaveText("Invoices");
});

test("makes an invoice in EUR and keeps the typed prices", async ({ page }) => {
	const customer = await addCustomer({ name: ownName("Hotel") });
	const { heading, currency, price, lines, totals, create, save } = form(page);
	const inEuro = /Net 900\.00 EUR\s*VAT 207\.00 EUR\s*Gross 1,107\.00 EUR/;
	await open(page, `/invoices/new?customerId=${customer.id}`);
	await expect(currency).toHaveValue("PLN");
	await fillLine(page, 1, "Montaż mebli", "2", "450");
	await expect(totals).toHaveText(/Gross 1,107\.00 PLN/);

	await currency.selectOption("EUR");
	await expect(totals).toHaveText(inEuro);
	await expect(price(1)).toHaveValue("450");
	await expect(lines).not.toContainText("PLN");
	await create.click();
	await expect(heading).toHaveText("Draft invoice");
	const total = page.getByRole("table", { name: "VAT summary" }).locator("tbody tr").last();
	await expect(total).toHaveText("Total900.00 EUR207.00 EUR1,107.00 EUR");
	// The rate is the one of the day of sending.
	await expect(page.getByText("NBP table")).toHaveCount(0);

	await page.getByRole("link", { name: "Edit" }).click();
	await expect(currency).toHaveValue("EUR");
	await expect(totals).toHaveText(inEuro);
	await currency.selectOption("PLN");
	await expect(totals).toHaveText(/Gross 1,107\.00 PLN/);
	await save.click();
	await expect(total).toHaveText("Total900.00 PLN207.00 PLN1,107.00 PLN");
});

test("nothing is sent until all errors are corrected", async ({ page }) => {
	const customer = await addCustomer({ name: ownName("Biuro") });
	const fields = form(page);
	const { heading, due, lines, name, quantity, price, add, create } = fields;
	await open(page);
	await due.fill("tomorrow");
	await create.click();
	await expect(fields.customer).toBeFocused();
	await expect(page.getByText("Enter a full date, e.g. 23 Oct 2026.")).toBeVisible();
	await expect(lines).toContainText("Name: This field is required.");
	await expect(lines).toContainText("Net unit price: This field is required.");

	await fields.customer.fill(customer.name);
	await fields.option.click();
	await due.fill(dayFromToday(0));
	await fillLine(page, 1, "Dojazd", "0", "1.234");
	await create.click();
	await expect(quantity(1)).toBeFocused();
	await expect(quantity(1)).toHaveAccessibleDescription(/out of the allowed range/);
	await expect(price(1)).toHaveAccessibleDescription(/wrong format/);

	await page.getByRole("button", { name: "Remove line 1" }).click();
	await expect(add).toBeFocused();
	await expect(page.getByText("Add at least one line.")).toBeVisible();
	await page.keyboard.press("Enter");
	await expect(name(1)).toBeFocused();
	await fillLine(page, 1, "Dojazd", "1", "0");
	await expect(page.getByText("Add at least one line.")).toHaveCount(0);
	await create.click();
	await expect(heading).toHaveText("Draft invoice");
});

test("keeps what was typed when the customer is refused", async ({ page }) => {
	const customer = await addCustomer({ name: ownName("Biuro") });
	const other = await addCustomer({ name: ownName("Sklep") });
	const fields = form(page);
	await open(page, `/invoices/new?customerId=${customer.id}`);
	await expect(page.getByRole("button", { name: `Remove ${customer.name}` })).toBeVisible();
	await fillLine(page, 1, "Dojazd", "3", "99,99");
	await send(await signIn(ADMIN), "POST", `/api/customers/${customer.id}/deactivate`, {
		version: 1,
	});
	await fields.create.click();

	await expect(page.getByText("This customer is inactive. Choose another one.")).toBeVisible();
	await expect(fields.customer).toBeFocused();
	await expect(fields.price(1)).toHaveValue("99,99");
	await fields.customer.fill(other.name);
	await fields.option.click();
	await fields.create.click();
	await expect(fields.heading).toHaveText("Draft invoice");
	await expect(page.getByRole("link", { name: other.name })).toBeVisible();
});

test("warns that a draft may already be saved after a lost answer", async ({ page }) => {
	const customer = await addCustomer({ name: ownName("Biuro") });
	const { create, totals, alert, question, heading } = form(page);
	await open(page, `/invoices/new?customerId=${customer.id}`);
	await fillLine(page, 1, "Dojazd", "1", "100");
	await expect(totals).toContainText("123.00 PLN");
	await page.route(
		"**/_serverFn/**",
		async (route) => {
			await route.fetch();
			await route.abort();
		},
		{ times: 1 },
	);
	await create.click();
	await expect(alert).toContainText("The draft may have been saved.");
	await alert.getByRole("link", { name: "invoices" }).click();
	await question.getByRole("button", { name: "Discard" }).click();
	await expect(heading).toHaveText("Invoices");
	await page.goto(`/invoices?customerId=${customer.id}`);
	await expect(page.getByRole("table", { name: "Invoices" }).locator("tbody tr")).toHaveCount(1);
});

test("asks before typed data is lost", async ({ page }) => {
	const { heading, name, question } = form(page);
	const list = page
		.getByRole("navigation", { name: "Main" })
		.getByRole("link", { name: "Invoices" });
	await open(page);
	await list.click();
	await expect(heading).toHaveText("Invoices");
	await page.goBack();
	await name(1).fill("Dojazd");
	await list.click();
	await expect(question).toContainText("Discard this invoice?");
	await question.getByRole("button", { name: "Keep editing" }).click();
	await expect(name(1)).toHaveValue("Dojazd");
	await list.click();
	await question.getByRole("button", { name: "Discard" }).click();
	await expect(heading).toHaveText("Invoices");
});

test("changes everything in a draft", async ({ page }) => {
	const customer = await addCustomer({ name: ownName("Biuro") });
	const other = await addCustomer({ name: ownName("Sklep") });
	const { id } = await addInvoice({ customer });
	const fields = form(page);
	const { heading, due, lines, add, save, question } = fields;
	await open(page, `/invoices/${id}`);
	await page.getByRole("link", { name: "Edit" }).click();
	await expect(heading).toHaveText("Edit draft invoice");
	await expect(page.getByRole("button", { name: `Remove ${customer.name}` })).toBeVisible();
	await expect(due).toHaveValue(dayText(dayFromToday(14)));
	await expect(fields.name(1)).toHaveValue("Assembly");
	await expect(fields.price(1)).toHaveValue("100.00");

	// Nothing typed, so nothing to ask about.
	await page.getByRole("link", { name: "Cancel" }).click();
	await expect(heading).toHaveText("Draft invoice");
	await page.getByRole("link", { name: "Edit" }).click();
	await fields.quantity(1).fill("9");
	await page.getByRole("link", { name: "Cancel" }).click();
	await question.getByRole("button", { name: "Keep editing" }).click();

	await fields.customer.fill(other.name);
	await fields.option.click();
	await due.fill("16.1.2099");
	await add.click();
	await fillLine(page, 2, "Dojazd", "2", "50");
	await page.getByRole("button", { name: "Remove line 1" }).click();
	await expect(lines).toHaveCount(1);
	await expect(fields.name(1)).toHaveValue("Dojazd");
	await save.click();

	await expect(heading).toHaveText("Draft invoice");
	await expect(page.getByRole("link", { name: other.name })).toBeVisible();
	await expect(page.getByText("16 Jan 2099")).toBeVisible();
	const rows = page.getByRole("table", { name: "Lines" }).locator("tbody tr");
	await expect(rows).toHaveCount(1);
	await expect(rows).toContainText("Dojazd");
	await expect(rows).toContainText("123.00 PLN");
});

test("a draft of a customer that is no longer active can be changed", async ({ page }) => {
	const customer = await addCustomer({ name: ownName("Biuro") });
	const { id } = await addInvoice({ customer });
	await send(await signIn(ADMIN), "POST", `/api/customers/${customer.id}/deactivate`, {
		version: 1,
	});
	const { heading, quantity, save } = form(page);
	await open(page, `/invoices/${id}/edit`);
	await expect(page.getByRole("button", { name: `Remove ${customer.name}` })).toBeVisible();
	await quantity(1).fill("2");
	await save.click();
	await expect(heading).toHaveText("Draft invoice");
	await expect(page.getByRole("table", { name: "Lines" })).toContainText("246.00 PLN");
});

test("somebody else changes and then sends the draft", async ({ page }) => {
	const invoice = await addInvoice({ customer: await addCustomer({ name: ownName("Biuro") }) });
	const { due, quantity, save, alert, heading } = form(page);
	const load = page.getByRole("button", { name: "Load current data" });
	await open(page, `/invoices/${invoice.id}/edit`);
	await quantity(1).fill("5");
	await changeDueDate(invoice, "2099-01-16", 1);
	await save.click();
	await expect(alert).toContainText("What you entered is still here.");
	await expect(quantity(1)).toHaveValue("5");
	await load.click();
	await expect(due).toHaveValue("16 Jan 2099");
	await expect(quantity(1)).toHaveValue("1");

	await quantity(1).fill("6");
	await moveInvoice(invoice, "send", 2);
	await save.click();
	await load.click();
	await expect(page.getByText("This invoice is no longer a draft")).toBeVisible();
	await page.getByRole("link", { name: "Go to the invoice" }).click();
	await expect(heading).toHaveText(/^INV-/);
});

test("an invoice of an order, or without a draft, is not edited", async ({ page }) => {
	const customer = await addCustomer({ name: ownName("Biuro") });
	const draft = await addOrderInvoice(await addOrder({ customer }));
	const sent = await addInvoice({ customer, status: "sent" });
	await open(page, `/invoices/${draft.id}`);
	await expect(page.getByRole("button", { name: "Change due date" })).toBeVisible();
	await expect(page.getByRole("link", { name: "Edit" })).toHaveCount(0);
	await page.goto(`/invoices/${draft.id}/edit`);
	await expect(page.getByText("come from the order and cannot change")).toBeVisible();
	await page.goto(`/invoices/${sent.id}/edit`);
	await expect(page.getByText("no longer a draft")).toBeVisible();

	for (const id of [randomUUID(), "not-an-identifier"]) {
		expect((await page.goto(`/invoices/${id}/edit`))?.status(), id).toBe(404);
	}
});

test("sales can neither make nor edit an invoice", async ({ page }) => {
	const { id } = await addInvoice({ customer: await addCustomer({ name: ownName("Biuro") }) });
	const { heading } = form(page);
	await open(page, "/invoices", "sales");
	await expect(heading).toHaveText("Invoices");
	await expect(page.getByRole("link", { name: "New invoice" })).toHaveCount(0);
	for (const address of ["/invoices/new", `/invoices/${id}/edit`]) {
		await page.goto(address);
		await expect(heading, address).toHaveText(/no access/);
	}
});
