import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import type { Role } from "../../src/api/generated/models";
import { addPerson } from "../support/accounts";
import { addCategory, addProduct } from "../support/catalog";
import { addCustomer, changeCustomer } from "../support/customers";
import { inPln, withoutExchangeRate } from "../support/exchangeRates";
import {
	addInvoice,
	addOrderInvoice,
	changeDueDate,
	dayFromToday,
	dayText,
	moveInvoice,
	OVERDUE,
} from "../support/invoices";
import { addOrder } from "../support/orders";
import { SignInScreen } from "../support/SignInScreen";

const DAY = /^\d{1,2} [A-Z][a-z]{2} \d{4}$/;
const TIME = /\d{1,2} [A-Z][a-z]{2} \d{4}, \d{2}:\d{2}/;
const NUMBER = /^INV-\d{4}-\d{5}$/;

const card = (page: Page) => ({
	heading: page.getByRole("heading", { level: 1 }),
	status: page.getByRole("region", { name: "Status" }).getByRole("status").last(),
	send: page.getByRole("button", { name: "Send invoice" }),
	pay: page.getByRole("button", { name: "Mark as paid" }),
	cancel: page.getByRole("button", { name: "Cancel invoice" }),
	remove: page.getByRole("button", { name: "Delete draft" }),
	question: page.getByRole("alertdialog"),
	lines: page.getByRole("table", { name: "Lines" }).locator("tbody tr"),
	vat: page.getByRole("table", { name: "VAT summary" }).locator("tbody tr"),
	value: (name: string) =>
		page
			.locator("dl > div")
			.filter({ has: page.getByRole("term").filter({ hasText: name }) })
			.getByRole("definition"),
});

async function open(page: Page, address: string, role: Role = "finance") {
	await page.goto(address);
	await new SignInScreen(page).signIn(await addPerson(role));
	await expect(page.getByRole("navigation", { name: "Main" })).toBeVisible();
}

test("an invoice of an order is sent and then paid", async ({ page }) => {
	const category = await addCategory({ name: `Biuro ${randomUUID()}` });
	const lamp = await addProduct({ name: "Lampa biurkowa", category, stock: 100 });
	const customer = await addCustomer({ name: "Biuro Plus" });
	const order = await addOrder({
		customer,
		lines: [{ productId: lamp.id, quantity: 30, discount: "10" }],
	});
	const { id } = await addOrderInvoice(order);
	const { heading, status, send, pay, cancel, remove, question, lines, vat, value } = card(page);
	await open(page, `/invoices/${id}`);

	await expect(heading).toHaveText("Draft invoice");
	await expect(status).toHaveText("Draft");
	await expect(value("Order")).toHaveText(order.number);
	await expect(value("Issued")).toHaveCount(0);
	await expect(lines.getByRole("cell")).toHaveText([
		`Lampa biurkowa${lamp.sku}`,
		"30",
		"129.99 PLNDiscount 10%",
		"3,509.73 PLN",
		"23%",
		"807.24 PLN",
		"4,316.97 PLN",
	]);
	await expect(vat.nth(0).getByRole("cell")).toHaveText([
		"23%",
		"3,509.73 PLN",
		"807.24 PLN",
		"4,316.97 PLN",
	]);

	await send.click();
	await expect(question).toContainText("Biuro Plus, 4,316.97 PLN");
	await expect(question).toContainText("No e-mail goes out");
	await question.getByRole("button", { name: "Not yet" }).click();
	await expect(question).toHaveCount(0);
	await expect(send).toBeFocused();
	await expect(status).toHaveText("Draft");

	await send.click();
	await question.getByRole("button", { name: "Send invoice" }).click();
	await expect(status).toHaveText("Sent");
	await expect(status).toBeFocused();
	await expect(heading).toHaveText(NUMBER);
	const number = await heading.innerText();
	await expect(page.getByText(`Sent as ${number}`)).toBeVisible();
	await expect(page.getByRole("navigation", { name: "Path" })).toHaveText(`SalesInvoices${number}`);
	await expect(value("Issued")).toHaveText(DAY);
	await expect(remove).toHaveCount(0);

	await pay.click();
	await expect(question).toContainText("The whole 4,316.97 PLN is paid.");
	await question.getByRole("button", { name: "Mark as paid" }).click();
	await expect(status).toHaveText("Paid");
	await expect(status).toBeFocused();
	await expect(value("Paid")).toHaveText(TIME);
	await expect(cancel).toHaveCount(0);
	await expect(page.getByRole("main").getByRole("button")).toHaveCount(0);

	await page.getByRole("link", { name: "Invoices" }).first().click();
	await page.getByRole("searchbox").fill(number);
	await expect(page.getByRole("table", { name: "Invoices" })).toContainText("Paid");
});

test("shows the sums of every VAT rate", async ({ page }) => {
	const unitPrice = { amount: "1.11", currency: "PLN" } as const;
	const line = (vatCategory: "standard" | "reduced" | "super_reduced" | "zero") => ({
		name: "Assembly",
		vatCategory,
		quantity: 1,
		unitPrice,
	});
	const { id } = await addInvoice({
		customer: await addCustomer({ name: "Biuro" }),
		lines: [
			line("zero"),
			line("standard"),
			line("standard"),
			line("standard"),
			line("super_reduced"),
			line("reduced"),
		],
	});
	const { vat, lines } = card(page);
	await open(page, `/invoices/${id}`);

	await expect(lines).toHaveCount(6);
	await expect(page.getByText("Discount")).toHaveCount(0);
	await expect(vat).toHaveText([
		/^23%3\.33 PLN0\.78 PLN4\.11 PLN$/,
		/^8%1\.11 PLN0\.09 PLN1\.20 PLN$/,
		/^5%1\.11 PLN0\.06 PLN1\.17 PLN$/,
		/^0%1\.11 PLN0\.00 PLN1\.11 PLN$/,
		/^Total6\.66 PLN0\.93 PLN7\.59 PLN$/,
	]);
});

test("a sent invoice in EUR shows its rate and the VAT in PLN", async ({ page }) => {
	const line = (vatCategory: "standard" | "reduced") =>
		({
			name: "Assembly",
			vatCategory,
			quantity: 1,
			unitPrice: { amount: "450.00", currency: "EUR" },
		}) as const;
	const customer = await addCustomer({ name: "Bürobedarf Nord" });
	const lines = [line("standard"), line("reduced")];
	const { id } = await addInvoice({ customer, currency: "EUR", lines });
	const { heading, send, question, vat, value } = card(page);
	await open(page, `/invoices/${id}`);
	await expect(vat.last()).toHaveText("Total900.00 EUR139.50 EUR1,039.50 EUR");
	await expect(value("Exchange rate")).toHaveCount(0);

	await send.click();
	await expect(question).toContainText("Bürobedarf Nord, 1,039.50 EUR");
	await question.getByRole("button", { name: "Send invoice" }).click();
	await expect(heading).toHaveText(NUMBER);
	await expect(value("Exchange rate")).toHaveText(
		/^1 EUR = 4\.\d{4} PLN, NBP table \d{3}\/A\/NBP\/\d{4} of \d{1,2} [A-Z][a-z]{2} \d{4}$/,
	);
	const [, rate = ""] = /= ([\d.]+) PLN/.exec(await value("Exchange rate").innerText()) ?? [];
	const [standard, reduced] = [inPln("103.50", rate), inPln("36.00", rate)];
	const sum = (Number(standard) + Number(reduced)).toFixed(2);
	await expect(vat).toHaveText([
		`23%450.00 EUR103.50 EUR${standard} PLN553.50 EUR`,
		`8%450.00 EUR36.00 EUR${reduced} PLN486.00 EUR`,
		`Total900.00 EUR139.50 EUR${sum} PLN1,039.50 EUR`,
	]);

	await page.setViewportSize({ width: 360, height: 740 });
	const rates = page.getByRole("list", { name: "VAT summary" }).getByRole("listitem");
	await expect(rates.last()).toContainText(`VAT in PLN${sum} PLN`);
});

test("a draft in EUR waits for the rate", async ({ page }) => {
	const customer = await addCustomer({ name: "Bürobedarf Nord" });
	const invoice = await addInvoice({ customer, currency: "EUR" });
	const { heading, status, send, question } = card(page);
	await open(page, `/invoices/${invoice.id}`);
	const bringBack = await withoutExchangeRate(page, invoice, '"send"');
	const confirm = async () => {
		await send.click();
		await question.getByRole("button", { name: "Send invoice" }).click();
	};

	await confirm();
	await expect(page.getByRole("alert")).toContainText("There is no exchange rate for today yet");
	await expect(heading).toHaveText("Draft invoice");
	await expect(status).toHaveText("Draft");
	await bringBack();
	await confirm();
	await expect(heading).toHaveText(NUMBER);
	await expect(page.getByRole("alert")).toHaveCount(0);
});

test("a sent invoice keeps its buyer, and a draft follows the customer", async ({ page }) => {
	const customer = await addCustomer({ name: "Biuro Plus" });
	const sent = await addInvoice({ customer, status: "sent" });
	const draft = await addInvoice({ customer });
	await changeCustomer(customer, { name: "Biuro Minus" });
	const { value } = card(page);

	await open(page, `/invoices/${sent.id}`);
	await expect(value("Customer")).toHaveText("Biuro Plus");
	await expect(value("Tax number")).toHaveText(/^DE \d{9}$/);
	await expect(value("Address")).toHaveText(/Długa 1\s*30-001 Kraków\s*Poland/);
	await expect(page.getByText("A draft shows the current data")).toHaveCount(0);

	await page.goto(`/invoices/${draft.id}`);
	await expect(value("Customer")).toHaveText("Biuro Minus");
	await expect(page.getByText("A draft shows the current data")).toBeVisible();
	await value("Customer").getByRole("link").click();
	await expect(page).toHaveURL(`/customers/${customer.id}`);
});

test("a cancelled invoice keeps its number", async ({ page }) => {
	const order = await addOrder({ customer: await addCustomer({ name: "Biuro" }) });
	const { id, number } = await addOrderInvoice(order, "sent");
	const { heading, status, cancel, question, value } = card(page);
	await open(page, `/invoices/${id}`);

	await cancel.click();
	await expect(question).toContainText(`${order.number} can then get another invoice.`);
	await question.getByRole("button", { name: "Cancel invoice" }).click();

	await expect(status).toHaveText("Cancelled");
	await expect(heading).toHaveText(number);
	await expect(value("Cancelled")).toHaveText(TIME);
	await expect(page.getByRole("main").getByRole("button")).toHaveCount(0);
});

test("a deleted draft is gone and the list says so once", async ({ page }) => {
	const customer = await addCustomer({ name: `Biuro ${randomUUID().slice(0, 8)}` });
	const { id } = await addInvoice({ customer });
	const { heading, remove, question } = card(page);
	const notice = page.getByText(`The draft for ${customer.name} has been deleted.`);
	await open(page, `/invoices?customerId=${customer.id}`);
	await page.getByRole("table", { name: "Invoices" }).getByRole("link").click();

	await remove.click();
	await question.getByRole("button", { name: "Keep draft" }).click();
	await expect(question).toHaveCount(0);
	await expect(remove).toBeFocused();
	await remove.click();
	await question.getByRole("button", { name: "Delete draft" }).click();

	await expect(page).toHaveURL("/invoices");
	await expect(notice).toBeVisible();
	await page.getByRole("searchbox").fill(customer.name);
	await expect(page.getByText("No invoices match these filters.")).toBeVisible();
	await page.reload();
	await expect(notice).toHaveCount(0);

	expect((await page.goto(`/invoices/${id}`))?.status()).toBe(404);
	await expect(heading).toHaveText("Page not found");
});

test("somebody sends the draft while its page is open", async ({ page }) => {
	const invoice = await addInvoice({ customer: await addCustomer({ name: "Biuro" }) });
	const { status, send, remove, pay, question } = card(page);
	await open(page, `/invoices/${invoice.id}`);
	await expect(status).toHaveText("Draft");
	await moveInvoice(invoice, "send", 1);

	await remove.click();
	await question.getByRole("button", { name: "Delete draft" }).click();
	await expect(page.getByRole("alert")).toContainText("Someone changed this in the meantime.");
	await expect(send).toBeDisabled();
	await page.getByRole("button", { name: "Load current data" }).click();

	await expect(page.getByRole("alert")).toHaveCount(0);
	await expect(status).toHaveText("Sent");
	await expect(status).toBeFocused();
	await expect(pay).toBeEnabled();
});

test("a draft with an old due date is not sent", async ({ page }) => {
	const customer = await addCustomer({ name: "Biuro" });
	const { id } = await addInvoice({ customer, dueDate: "2020-01-16" });
	const { status, send, question } = card(page);
	await open(page, `/invoices/${id}`);
	await expect(page.getByText("The due date has passed.")).toBeVisible();

	await send.click();
	await question.getByRole("button", { name: "Send invoice" }).click();

	await expect(page.getByRole("alert")).toContainText("The due date has passed.");
	await expect(status).toHaveText("Draft");
	await expect(send).toBeEnabled();

	// The window already suggests a day that is fine.
	await page.getByRole("button", { name: "Change due date" }).click();
	await expect(page.getByRole("alert")).toHaveCount(0);
	const window = page.getByRole("dialog");
	await expect(window.getByRole("textbox", { name: "Due date" })).toHaveValue(
		dayText(dayFromToday(14)),
	);
	await window.getByRole("textbox", { name: "Due date" }).fill("2020-01-17");
	await expect(window).toContainText("This day has passed.");
	await window.getByRole("textbox", { name: "Due date" }).fill(dayFromToday(0));
	await window.getByRole("button", { name: "Save" }).click();
	await expect(window).toHaveCount(0);
	await expect(page.getByText("The due date has been changed.")).toBeVisible();
	await expect(page.getByText("The due date has passed.")).toHaveCount(0);

	await send.click();
	await question.getByRole("button", { name: "Send invoice" }).click();
	await expect(status).toHaveText("Sent");
	await expect(page.getByText("The due date has been changed.")).toHaveCount(0);
	await expect(page.getByRole("button", { name: "Change due date" })).toHaveCount(0);
});

test("somebody changes the draft while its due date is being changed", async ({ page }) => {
	const invoice = await addInvoice({ customer: await addCustomer({ name: "Biuro" }) });
	const { status, value } = card(page);
	const window = page.getByRole("dialog");
	const due = window.getByRole("textbox", { name: "Due date" });
	const save = window.getByRole("button", { name: "Save" });
	const load = window.getByRole("button", { name: "Load current data" });
	await open(page, `/invoices/${invoice.id}`);
	await page.getByRole("button", { name: "Change due date" }).click();
	await changeDueDate(invoice, "2099-01-16", 1);

	await due.fill("2098-01-16");
	await save.click();
	await expect(window.getByRole("alert")).toContainText("What you entered is still here.");
	await expect(due).toHaveValue("16 Jan 2098");
	await load.click();
	await expect(due).toHaveValue("16 Jan 2099");
	await due.fill("2098-01-16");
	await save.click();
	await expect(window).toHaveCount(0);
	await expect(value("Due")).toHaveText("16 Jan 2098");

	await page.getByRole("button", { name: "Change due date" }).click();
	await moveInvoice(invoice, "send", 3);
	await due.fill("2097-01-16");
	await save.click();
	await load.click();
	await expect(window).toHaveCount(0);
	await expect(status).toHaveText("Sent");
	await expect(status).toBeFocused();
	await expect(value("Due")).toHaveText("16 Jan 2098");
});

test("sales sees the same data and cannot change it", async ({ page }) => {
	const { heading, value, lines } = card(page);
	await open(page, `/invoices?search=${OVERDUE.number}`, "sales");
	await page.getByRole("table", { name: "Invoices" }).getByRole("link").click();

	await expect(heading).toHaveText(OVERDUE.number);
	const main = page.getByRole("main");
	await expect(main.getByText("Overdue")).toBeVisible();
	await expect(value("Customer")).toHaveText(OVERDUE.buyerName);
	await expect(value("Tax number")).toHaveCount(0);
	await expect(value("Due")).toHaveText("16 Jan 2020");
	await expect(lines).toHaveCount(1);
	await expect(main.getByRole("button")).toHaveCount(0);
});

test("the warehouse has no access to an invoice", async ({ page }) => {
	const { id, number } = await addInvoice({
		customer: await addCustomer({ name: "Biuro" }),
		status: "sent",
	});
	await open(page, `/invoices/${id}`, "warehouse");

	await expect(card(page).heading).toHaveText("You have no access to this page");
	await expect(page.getByText(number)).toHaveCount(0);
});

test("an invoice that does not exist is not found", async ({ page }) => {
	const missing = [randomUUID(), "not-an-identifier", "..%2Faccounts"];
	await open(page, `/invoices/${missing[0]}`);
	for (const id of missing) {
		const answer = await page.goto(`/invoices/${id}`);
		expect(answer?.status(), id).toBe(404);
		await expect(card(page).heading).toHaveText("Page not found");
	}
});

test("on a phone each line and each rate is a card", async ({ page }) => {
	await page.setViewportSize({ width: 360, height: 740 });
	const order = await addOrder({ customer: await addCustomer({ name: "Biuro" }) });
	const { id } = await addOrderInvoice(order);
	await page.goto(`/invoices/${id}`);
	await new SignInScreen(page).signIn(await addPerson("finance"));

	const line = page.getByRole("list", { name: "Lines" }).getByRole("listitem");
	await expect(line).toHaveCount(1);
	for (const text of ["Lamp", "1 × 129.99 PLN", "VAT 23%, 29.90 PLN", "Gross 159.89 PLN"]) {
		await expect(line).toContainText(text);
	}
	const rates = page.getByRole("list", { name: "VAT summary" }).getByRole("listitem");
	await expect(rates).toHaveCount(2);
	await expect(rates.last()).toContainText("Total");
	await expect(rates.last()).toContainText("159.89 PLN");
});
