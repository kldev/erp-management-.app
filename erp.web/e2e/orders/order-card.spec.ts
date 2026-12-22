import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import type { Role } from "../../src/api/generated/models";
import { addPerson } from "../support/accounts";
import { addCategory, addProduct, changeProduct } from "../support/catalog";
import { addCustomer } from "../support/customers";
import { addOrderInvoice, dayFromToday, dayText } from "../support/invoices";
import { addOrder, moveOrder } from "../support/orders";
import { SignInScreen } from "../support/SignInScreen";

const ADDRESS = {
	street: "Długa 14",
	postalCode: "31-147",
	city: "Kraków",
	country: "PL",
} as const;
const TIME = /\d{1,2} [A-Z][a-z]{2} \d{4}, \d{2}:\d{2}/;

const card = (page: Page) => ({
	heading: page.getByRole("heading", { level: 1 }),
	status: page.getByRole("region", { name: "Status" }).getByRole("status"),
	ship: page.getByRole("button", { name: "Mark as shipped" }),
	deliver: page.getByRole("button", { name: "Mark as delivered" }),
	cancel: page.getByRole("button", { name: "Cancel order" }),
	question: page.getByRole("alertdialog"),
	lines: page.getByRole("table", { name: "Products" }).locator("tbody tr"),
	value: (name: string) =>
		page
			.locator("dl > div")
			.filter({ has: page.getByRole("term").filter({ hasText: name }) })
			.getByRole("definition"),
});

async function open(page: Page, address: string, role: Role = "sales") {
	await page.goto(address);
	await new SignInScreen(page).signIn(await addPerson(role));
	await expect(page.getByRole("navigation", { name: "Main" })).toBeVisible();
}

async function addGoods() {
	const category = await addCategory({ name: `Biuro ${randomUUID()}` });
	return addProduct({ name: "Lampa biurkowa", category, stock: 100 });
}

test("shows what was ordered, with the prices of that moment", async ({ page }) => {
	const lamp = await addGoods();
	const customer = await addCustomer({ name: "Biuro Plus" });
	const { id, number } = await addOrder({
		customer,
		deliveryAddress: ADDRESS,
		lines: [{ productId: lamp.id, quantity: 30, discount: "10" }],
	});
	await changeProduct(lamp, { name: "Other lamp", price: { amount: "1.00", currency: "PLN" } });
	const { heading, value, lines } = card(page);
	await open(page, `/orders/${id}`);

	await expect(heading).toHaveText(number);
	await expect(page.getByRole("navigation", { name: "Path" })).toHaveText(`SalesOrders${number}`);
	await expect(value("Delivery to")).toHaveText(/Długa 14\s*31-147 Kraków\s*Poland/);
	await expect(value("Created")).toHaveText(new RegExp(`${TIME.source} by Administrator`));
	await expect(lines).toHaveCount(1);
	await expect(lines.getByRole("cell")).toHaveText([
		lamp.sku,
		"Lampa biurkowa",
		"Standard",
		"30",
		"129.99 PLN",
		"10%",
		"3,509.73 PLN",
	]);
	await expect(page.getByText("Net total")).toBeVisible();

	await value("Customer").getByRole("link", { name: "Biuro Plus" }).click();
	await expect(page).toHaveURL(`/customers/${customer.id}`);
});

test("an order is shipped and then delivered", async ({ page }) => {
	const { id, number } = await addOrder({ customer: await addCustomer({ name: "Biuro" }) });
	const { status, ship, deliver, cancel, question, value } = card(page);
	await open(page, `/orders/${id}`);
	await expect(status).toHaveText("Pending");
	await expect(deliver).toHaveCount(0);

	await ship.click();
	await expect(question).toContainText(`Mark ${number} as shipped?`);
	await expect(question).toContainText("can no longer be cancelled");
	await question.getByRole("button", { name: "Not yet" }).click();
	await expect(question).toHaveCount(0);
	await expect(ship).toBeFocused();
	await expect(status).toHaveText("Pending");

	await ship.click();
	await question.getByRole("button", { name: "Mark as shipped" }).click();
	await expect(status).toHaveText("Shipped");
	await expect(status).toBeFocused();
	await expect(value("Shipped")).toHaveText(TIME);
	await expect(cancel).toHaveCount(0);

	await deliver.click();
	await question.getByRole("button", { name: "Mark as delivered" }).click();
	await expect(status).toHaveText("Delivered");
	await expect(status).toBeFocused();
	await expect(value("Delivered")).toHaveText(TIME);
	await expect(page.getByRole("main").getByRole("button")).toHaveCount(0);

	// The list, already seen or not, has the new status too.
	await page.getByRole("link", { name: "Orders" }).first().click();
	await page.getByRole("searchbox").fill(number);
	await expect(page.getByRole("table", { name: "Orders" }).locator("tbody tr")).toHaveCount(1);
	await expect(page.getByRole("table", { name: "Orders" })).toContainText("Delivered");
});

test("a cancelled order gives its goods back, also on the page of a product", async ({ page }) => {
	const lamp = await addGoods();
	const { id } = await addOrder({
		customer: await addCustomer({ name: "Biuro" }),
		lines: [{ productId: lamp.id, quantity: 30, discount: "" }],
	});
	const { status, cancel, question, value } = card(page);
	const stock = page.getByRole("table", { name: "Movements" }).locator("tbody tr");
	await open(page, `/orders/${id}`);
	await page.getByRole("link", { name: "Lampa biurkowa" }).click();
	await expect(stock.first()).toContainText("70");
	await page.goBack();

	await cancel.click();
	await expect(question).toContainText("All its goods go back to the stock.");
	await question.getByRole("button", { name: "Cancel order" }).click();
	await expect(status).toHaveText("Cancelled");
	await expect(value("Cancelled")).toHaveText(TIME);
	await expect(page.getByRole("main").getByRole("button")).toHaveCount(0);

	await page.getByRole("link", { name: "Lampa biurkowa" }).click();
	await expect(stock.first()).toContainText("100");
});

test("somebody cancels the order while its page is open", async ({ page }) => {
	const order = await addOrder({ customer: await addCustomer({ name: "Biuro" }) });
	const { status, ship, question } = card(page);
	await open(page, `/orders/${order.id}`);
	await expect(status).toHaveText("Pending");
	await moveOrder(order, "cancel");

	await ship.click();
	await question.getByRole("button", { name: "Mark as shipped" }).click();
	await expect(page.getByRole("alert")).toContainText("Someone changed this in the meantime.");
	await expect(ship).toBeDisabled();
	await page.getByRole("button", { name: "Load current data" }).click();

	await expect(page.getByRole("alert")).toHaveCount(0);
	await expect(status).toHaveText("Cancelled");
	await expect(status).toBeFocused();
	await expect(ship).toHaveCount(0);
});

test("finance sees the same data and can only invoice it", async ({ page }) => {
	const customer = await addCustomer({ name: "Biuro Plus" });
	const { id, number } = await addOrder({ customer });
	const { heading, value, lines } = card(page);
	await open(page, `/orders/${id}`, "finance");

	await expect(heading).toHaveText(number);
	const main = page.getByRole("main");
	await expect(main.getByText("Pending", { exact: true })).toBeVisible();
	await expect(value("Customer")).toHaveText("Biuro Plus");
	await expect(value("Pickup at")).toContainText("Składowa 1");
	await expect(lines).toHaveCount(1);
	// Finance does not see the catalog.
	await expect(lines.getByRole("link")).toHaveCount(0);
	await expect(main.getByRole("button")).toHaveText(["Create invoice"]);
});

test("finance makes an invoice from an order", async ({ page }) => {
	const order = await addOrder({ customer: await addCustomer({ name: "Biuro Plus" }) });
	const create = page.getByRole("button", { name: "Create invoice" });
	const window = page.getByRole("dialog");
	const due = window.getByRole("textbox", { name: "Due date" });
	const save = window.getByRole("button", { name: "Create draft" });
	await open(page, `/orders/${order.id}`, "finance");
	await expect(page.getByText("Not invoiced yet")).toBeVisible();

	await create.click();
	await expect(due).toHaveValue(dayText(dayFromToday(14)));
	await expect(due).toBeFocused();
	await due.fill("31.02.2099");
	await save.click();
	await expect(window).toContainText("Enter a full date, e.g. 23 Oct 2026.");
	await expect(due).toBeFocused();
	await due.fill("31.12.1999");
	await save.click();
	await expect(window).toContainText("This value is out of the allowed range.");
	await expect(due).toHaveValue("31 Dec 1999");
	await due.fill("16/1/99");
	await save.click();

	await expect(page).toHaveURL(/\/invoices\/[0-9a-f-]{36}$/);
	const { heading, value } = card(page);
	await expect(heading).toHaveText("Draft invoice");
	await expect(value("Due")).toHaveText("16 Jan 2099");
	await value("Order").getByRole("link", { name: order.number }).click();

	const invoice = page.getByRole("region", { name: "Invoice" });
	await expect(invoice.getByText("Draft")).toHaveCount(1);
	await expect(create).toHaveCount(0);
	await invoice.getByRole("link").click();
	await expect(heading).toHaveText("Draft invoice");
});

test("somebody else makes the invoice first", async ({ page }) => {
	const order = await addOrder({ customer: await addCustomer({ name: "Biuro" }) });
	await open(page, `/orders/${order.id}`, "finance");
	await page.getByRole("button", { name: "Create invoice" }).click();
	const { number } = await addOrderInvoice(order, "sent");
	await page.getByRole("button", { name: "Create draft" }).click();

	await expect(page.getByRole("dialog")).toHaveCount(0);
	await expect(page.getByRole("alert")).toHaveText("This order already has an invoice.");
	await expect(page.getByRole("link", { name: number })).toBeVisible();
	await expect(page.getByRole("button", { name: "Create invoice" })).toHaveCount(0);
});

test("an order with an invoice says what to do before cancelling it", async ({ page }) => {
	const customer = await addCustomer({ name: "Biuro" });
	const order = await addOrder({ customer });
	const { ship, cancel, question, status } = card(page);
	await open(page, `/orders/${order.id}`);
	await expect(page.getByRole("button", { name: "Create invoice" })).toHaveCount(0);
	const { number } = await addOrderInvoice(order, "sent");

	await cancel.click();
	await question.getByRole("button", { name: "Cancel order" }).click();
	await page.getByRole("button", { name: "Load current data" }).click();
	await expect(status).toBeFocused();
	await expect(cancel).toHaveCount(0);
	await expect(ship).toBeEnabled();
	await expect(page.getByText("To cancel this order, cancel its invoice first.")).toBeVisible();
	await expect(page.getByRole("link", { name: number })).toBeVisible();

	for (const [state, text] of [
		["draft", "delete the draft of its invoice first"],
		["paid", "cannot be cancelled, because its invoice is paid"],
	] as const) {
		const other = await addOrder({ customer });
		await addOrderInvoice(other, state);
		await page.goto(`/orders/${other.id}`);
		await expect(page.getByText(text)).toBeVisible();
		await expect(cancel).toHaveCount(0);
	}
});

test("the warehouse has no access to an order", async ({ page }) => {
	const { id, number } = await addOrder({ customer: await addCustomer({ name: "Biuro" }) });
	await open(page, `/orders/${id}`, "warehouse");

	await expect(card(page).heading).toHaveText("You have no access to this page");
	await expect(page.getByText(number)).toHaveCount(0);
});

test("an order that does not exist is not found", async ({ page }) => {
	const missing = [randomUUID(), "not-an-identifier", "..%2Faccounts"];
	await open(page, `/orders/${missing[0]}`);
	for (const id of missing) {
		const answer = await page.goto(`/orders/${id}`);
		expect(answer?.status(), id).toBe(404);
		await expect(card(page).heading).toHaveText("Page not found");
	}
});

test("on a phone each product is a card", async ({ page }) => {
	await page.setViewportSize({ width: 360, height: 740 });
	const lamp = await addGoods();
	const { id } = await addOrder({
		customer: await addCustomer({ name: "Biuro" }),
		lines: [{ productId: lamp.id, quantity: 30, discount: "12.5" }],
	});
	await page.goto(`/orders/${id}`);
	await new SignInScreen(page).signIn(await addPerson("sales"));

	const line = page.getByRole("list", { name: "Products" }).getByRole("listitem");
	await expect(line).toHaveCount(1);
	for (const text of ["Lampa biurkowa", lamp.sku, "30 × 129.99 PLN", "Discount 12.5%"]) {
		await expect(line).toContainText(text);
	}
});
