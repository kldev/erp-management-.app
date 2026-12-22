import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import { addPerson } from "../support/accounts";
import { addCustomer } from "../support/customers";
import { addInvoice, addOrderInvoice, OVERDUE } from "../support/invoices";
import { addOrder } from "../support/orders";
import { SignInScreen } from "../support/SignInScreen";

/** Tests run at once on one database, so each of them looks only for invoices of its own customers. */
const ownName = (name: string) => `${name} ${randomUUID().slice(0, 8)}`;

const DAY = /^\d{1,2} [A-Z][a-z]{2} \d{4}$/;
const rows = (page: Page) => page.getByRole("table", { name: "Invoices" }).locator("tbody tr");
const searchField = (page: Page) =>
	page.getByRole("searchbox", { name: "Number, order or customer" });

async function open(page: Page, address: string, role: "sales" | "finance" = "finance") {
	await page.goto(address);
	await new SignInScreen(page).signIn(await addPerson(role));
	await expect(page.getByRole("heading", { level: 1 })).toHaveText("Invoices");
}

test("shows the newest invoices first and keeps the filters in the address", async ({ page }) => {
	await page.setViewportSize({ width: 1440, height: 800 });
	const customer = await addCustomer({ name: ownName("Biuro") });
	const order = await addOrder({ customer });
	const sent = await addOrderInvoice(order, "sent");
	await addInvoice({ customer });
	const paid = await addInvoice({ customer, status: "paid" });
	await open(page, "/invoices");

	await searchField(page).fill(customer.name.toUpperCase());
	await expect(rows(page)).toHaveCount(3);
	await expect(rows(page).getByRole("link")).toHaveText([
		paid.number,
		`Draft, ${customer.name}`,
		sent.number,
	]);
	await expect(rows(page).nth(2).getByRole("cell")).toHaveText([
		sent.number,
		customer.name,
		order.number,
		DAY,
		DAY,
		"Sent",
		"159.89 PLN",
	]);
	await expect(rows(page).nth(1).getByRole("cell")).toHaveText([
		/^Draft/,
		customer.name,
		"–",
		"–",
		DAY,
		"Draft",
		"123.00 PLN",
	]);

	await page.getByLabel("Status").selectOption("Paid");
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page)).toContainText(paid.number);
	await expect(page).toHaveURL(/status=paid/);

	await page.reload();
	await expect(rows(page)).toHaveCount(1);
	await expect(searchField(page)).toHaveValue(customer.name.toUpperCase());
	await expect(page.getByLabel("Status")).toHaveValue("paid");

	await page.getByLabel("Status").selectOption("Cancelled");
	await expect(page.getByText("No invoices match these filters.")).toBeVisible();
	await page.getByRole("button", { name: "Clear filters" }).click();
	await expect(page).toHaveURL("/invoices");
	await expect(rows(page).first()).toBeVisible();
});

test("finds an invoice by its number and its order, and opens it", async ({ page }) => {
	const order = await addOrder({ customer: await addCustomer({ name: ownName("Biuro") }) });
	const { id, number } = await addOrderInvoice(order, "sent");
	await open(page, "/invoices", "sales");

	await searchField(page).fill(order.number);
	await expect(rows(page)).toHaveCount(1);
	await searchField(page).fill(number.toLowerCase());
	await expect(rows(page)).toHaveCount(1);
	await page.getByRole("link", { name: number }).click();

	await expect(page).toHaveURL(`/invoices/${id}`);
});

test("shows what is overdue", async ({ page }) => {
	const customer = await addCustomer({ name: ownName("Biuro") });
	await addInvoice({ customer, status: "sent" });
	await open(page, `/invoices?search=${encodeURIComponent(customer.name)}`);
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page)).toContainText("Sent");

	await page.getByLabel("Status").selectOption("Overdue");
	await expect(page.getByText("No invoices match these filters.")).toBeVisible();
	await searchField(page).fill(OVERDUE.buyerName);
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page)).toContainText(OVERDUE.number);
	await expect(rows(page).getByText("Overdue")).toBeVisible();

	// It is still a sent invoice.
	await page.getByLabel("Status").selectOption("Sent");
	await expect(rows(page)).toContainText(OVERDUE.number);
});

test("shows the invoices of one customer until the filter is taken off", async ({ page }) => {
	const customer = await addCustomer({ name: ownName("Biuro") });
	const other = await addCustomer({ name: ownName("Sklep") });
	const { number } = await addInvoice({ customer, status: "sent" });
	await addInvoice({ customer: other });
	await open(page, `/invoices?customerId=${customer.id}`);

	await expect(page.getByText(`Only invoices of ${customer.name}`)).toBeVisible();
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page)).toContainText(number);

	await page.getByRole("button", { name: "Show all customers" }).click();
	await expect(page).toHaveURL("/invoices");
	await searchField(page).fill(other.name);
	// The rows of the first customer stay for a moment, so their number alone proves nothing.
	await expect(rows(page)).toContainText([other.name]);
});

test("goes through the pages", async ({ page }) => {
	const customer = await addCustomer({ name: ownName("Biuro") });
	const { number } = await addInvoice({ customer, status: "sent" });
	await Promise.all(Array.from({ length: 20 }, () => addInvoice({ customer })));
	await open(page, `/invoices?customerId=${customer.id}`);

	await expect(rows(page)).toHaveCount(20);
	await page.getByRole("button", { name: "Next" }).click();
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page)).toContainText(number);
	await expect(page).toHaveURL(/page=2/);

	await page.getByLabel("Status").selectOption("Draft");
	await expect(rows(page)).toHaveCount(20);
	await expect(page).not.toHaveURL(/page=/);
});

test("wrong filters in the address are left out", async ({ page }) => {
	const customer = await addCustomer({ name: ownName("Biuro") });
	await addInvoice({ customer });
	await open(
		page,
		`/invoices?search=${encodeURIComponent(customer.name)}&status=shipped&customerId=1&page=-3`,
	);

	await expect(rows(page)).toHaveCount(1);
	await expect(page.getByLabel("Status")).toHaveValue("");
	await expect(page.getByText("Only invoices of")).toHaveCount(0);
});

test("on a phone each invoice is a card", async ({ page }) => {
	await page.setViewportSize({ width: 360, height: 740 });
	const customer = await addCustomer({ name: ownName("Biuro") });
	const { number } = await addInvoice({ customer, status: "paid" });
	await open(page, `/invoices?customerId=${customer.id}`);

	const card = page.getByRole("list", { name: "Invoices" }).getByRole("listitem");
	await expect(card).toHaveCount(1);
	for (const text of [number, customer.name, "Paid", "Due", "123.00 PLN"]) {
		await expect(card).toContainText(text);
	}
});
