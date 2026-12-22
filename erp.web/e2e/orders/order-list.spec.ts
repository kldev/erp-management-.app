import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import { addPerson } from "../support/accounts";
import { addCustomer } from "../support/customers";
import { addOrderInvoice } from "../support/invoices";
import { addOrder } from "../support/orders";
import { SignInScreen } from "../support/SignInScreen";

/** Tests run at once on one database, so each of them looks only for orders of its own customers. */
const ownName = (name: string) => `${name} ${randomUUID().slice(0, 8)}`;

const rows = (page: Page) => page.getByRole("table", { name: "Orders" }).locator("tbody tr");
const searchField = (page: Page) => page.getByRole("searchbox", { name: "Number or customer" });
const tabs = (page: Page) => page.getByRole("navigation", { name: "Orders by status" });
const tab = (page: Page, name: string) => tabs(page).getByRole("link", { name });
const currentTab = (page: Page) => tabs(page).locator('[aria-current="page"]');

async function open(page: Page, address: string, role: "sales" | "finance" = "sales") {
	await page.goto(address);
	await new SignInScreen(page).signIn(await addPerson(role));
	await expect(page.getByRole("heading", { level: 1 })).toHaveText("Orders");
}

test("shows the newest orders first and keeps the filters in the address", async ({ page }) => {
	const customer = await addCustomer({ name: ownName("Biuro") });
	const first = await addOrder({ customer });
	const second = await addOrder({ customer, status: "shipped" });
	const third = await addOrder({ customer, status: "cancelled" });
	await open(page, "/orders", "finance");

	await searchField(page).fill(customer.name.toUpperCase());
	await expect(rows(page)).toHaveCount(3);
	await expect(rows(page).getByRole("link")).toHaveText([
		third.number,
		second.number,
		first.number,
	]);
	await expect(rows(page).nth(1).getByRole("cell")).toHaveText([
		second.number,
		/^\d{1,2} [A-Z][a-z]{2} \d{4}, \d{2}:\d{2}$/,
		customer.name,
		"Shipped",
		"129.99 PLN",
	]);

	await tab(page, "Pending").click();
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page)).toContainText(first.number);
	await expect(page).toHaveURL(/status=pending/);

	await page.reload();
	await expect(rows(page)).toHaveCount(1);
	await expect(searchField(page)).toHaveValue(customer.name.toUpperCase());
	await expect(currentTab(page)).toHaveText("Pending");

	await tab(page, "Delivered").click();
	await expect(page.getByText("No orders match these filters.")).toBeVisible();
	await page.getByRole("button", { name: "Clear filters" }).click();
	await expect(page).toHaveURL("/orders");
	await expect(rows(page).first()).toBeVisible();
});

test("each status has its own view, which keeps the other filters", async ({ page }) => {
	const customer = await addCustomer({ name: ownName("Biuro") });
	const numbers: Record<string, string> = {};
	for (const status of ["pending", "shipped", "delivered", "cancelled"] as const) {
		numbers[status] = (await addOrder({ customer, status })).number;
	}
	await open(page, `/orders?customerId=${customer.id}`);
	await expect(tabs(page).getByRole("link")).toHaveText([
		"All",
		"Pending",
		"Shipped",
		"Delivered",
		"Cancelled",
	]);
	await expect(currentTab(page)).toHaveText(["All"]);
	await expect(rows(page)).toHaveCount(4);

	for (const [name, status] of [
		["Pending", "pending"],
		["Shipped", "shipped"],
		["Delivered", "delivered"],
		["Cancelled", "cancelled"],
	] as const) {
		await tab(page, name).click();
		await expect(currentTab(page)).toHaveText([name]);
		await expect(rows(page).getByRole("link")).toHaveText([numbers[status] ?? ""]);
	}
	await expect(page.getByText(`Only orders of ${customer.name}`)).toBeVisible();

	await page.goBack();
	await expect(currentTab(page)).toHaveText(["Delivered"]);
	await tab(page, "All").focus();
	await page.keyboard.press("Enter");
	await expect(currentTab(page)).toHaveText(["All"]);
	await expect(rows(page)).toHaveCount(4);
	await expect(page).not.toHaveURL(/status=/);
});

test("shows what still needs an invoice", async ({ page }) => {
	const customer = await addCustomer({ name: ownName("Biuro") });
	const waiting = await addOrder({ customer });
	const invoiced = await addOrder({ customer });
	await addOrderInvoice(invoiced);
	const again = await addOrder({ customer });
	await addOrderInvoice(again, "cancelled");
	await addOrder({ customer, status: "cancelled" });
	await open(page, `/orders?customerId=${customer.id}`, "finance");
	await expect(rows(page)).toHaveCount(4);

	const filter = page.getByLabel("Invoice");
	await filter.selectOption("Not invoiced");
	await expect(rows(page).getByRole("link")).toHaveText([again.number, waiting.number]);
	await expect(page).toHaveURL(/invoiced=false/);
	await page.reload();
	await expect(filter).toHaveValue("no");
	await expect(rows(page)).toHaveCount(2);

	await filter.selectOption("Invoiced");
	await expect(rows(page).getByRole("link")).toHaveText([invoiced.number]);
	await filter.selectOption("All");
	await expect(rows(page)).toHaveCount(4);
});

test("finds an order by its number and opens it", async ({ page }) => {
	const { id, number } = await addOrder({
		customer: await addCustomer({ name: ownName("Biuro") }),
	});
	await open(page, "/orders");

	await searchField(page).fill(number.toLowerCase());
	await expect(rows(page)).toHaveCount(1);
	await page.getByRole("link", { name: number }).click();

	await expect(page).toHaveURL(`/orders/${id}`);
});

test("shows the orders of one customer until the filter is taken off", async ({ page }) => {
	const customer = await addCustomer({ name: ownName("Biuro") });
	const other = await addCustomer({ name: ownName("Sklep") });
	const { number } = await addOrder({ customer });
	await addOrder({ customer: other });
	await open(page, `/orders?customerId=${customer.id}`);

	await expect(page.getByText(`Only orders of ${customer.name}`)).toBeVisible();
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page)).toContainText(number);

	await page.getByRole("button", { name: "Show all customers" }).click();
	await expect(page).toHaveURL("/orders");
	await expect(page.getByText("Only orders of")).toHaveCount(0);
	await searchField(page).fill(other.name);
	// The rows of the first customer stay for a moment, so their number alone proves nothing.
	await expect(rows(page)).toContainText([other.name]);
});

test("goes through the pages", async ({ page }) => {
	const customer = await addCustomer({ name: ownName("Biuro") });
	const { number } = await addOrder({ customer });
	await Promise.all(Array.from({ length: 20 }, () => addOrder({ customer })));
	await open(page, `/orders?customerId=${customer.id}`);

	await expect(rows(page)).toHaveCount(20);
	await page.getByRole("button", { name: "Next" }).click();
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page)).toContainText(number);
	await expect(page).toHaveURL(/page=2/);

	await tab(page, "Pending").click();
	await expect(rows(page)).toHaveCount(20);
	await expect(page).not.toHaveURL(/page=/);
});

test("wrong filters in the address are left out", async ({ page }) => {
	const customer = await addCustomer({ name: ownName("Biuro") });
	await addOrder({ customer });
	await open(
		page,
		`/orders?search=${encodeURIComponent(customer.name)}&status=draft&customerId=1&page=-3`,
	);

	await expect(rows(page)).toHaveCount(1);
	await expect(currentTab(page)).toHaveText("All");
	await expect(page.getByText("Only orders of")).toHaveCount(0);
});

test("on a phone each order is a card", async ({ page }) => {
	await page.setViewportSize({ width: 360, height: 740 });
	const customer = await addCustomer({ name: ownName("Biuro") });
	const { number } = await addOrder({ customer, status: "delivered" });
	await open(page, `/orders?customerId=${customer.id}`);

	const card = page.getByRole("list", { name: "Orders" }).getByRole("listitem");
	await expect(card).toHaveCount(1);
	for (const text of [number, customer.name, "Delivered", "129.99 PLN"]) {
		await expect(card).toContainText(text);
	}

	// All tabs are visible without scrolling them.
	const { scrollWidth, clientWidth } = await tabs(page).evaluate((nav) => ({
		scrollWidth: nav.scrollWidth,
		clientWidth: nav.clientWidth,
	}));
	expect(scrollWidth).toBeLessThanOrEqual(clientWidth);
	await tab(page, "Cancelled").click();
	await expect(page.getByText("No orders match these filters.")).toBeVisible();
});
