import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import type { Role } from "../src/api/generated/models";
import { addPerson } from "./accounts";
import { addCategory, addProduct, changeProduct } from "./catalog";
import { addCustomer } from "./customers";
import { addOrder, moveOrder } from "./orders";
import { SignInScreen } from "./SignInScreen";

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

test("finance sees the same data and cannot change it", async ({ page }) => {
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
	await expect(main.getByRole("button")).toHaveCount(0);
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
