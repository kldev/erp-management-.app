import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import { addPerson } from "../support/accounts";
import { addCategory, addProduct } from "../support/catalog";
import { addCustomer } from "../support/customers";
import { addOrderInvoice, dayFromToday, OVERDUE } from "../support/invoices";
import { addOrder } from "../support/orders";
import { SignInScreen } from "../support/SignInScreen";

/** The only invoice of that time is the one of 2 January 2020, for 100.00 net. */
const LONG_AGO = "/reports/sales?from=2020-01-01&to=2020-02-29";

const from = (page: Page) => page.getByRole("textbox", { name: "From" });
const to = (page: Page) => page.getByRole("textbox", { name: "To" });
const show = (page: Page) => page.getByRole("button", { name: "Show", exact: true });
const cellsOf = (page: Page, table: string, row: string | RegExp) =>
	page.getByRole("table", { name: table }).getByRole("row", { name: row }).getByRole("cell");

async function open(page: Page, address: string) {
	await page.goto(address);
	await new SignInScreen(page).signIn(await addPerson("finance"));
}

test("shows the sums, months, customers and services of a period", async ({ page }) => {
	await open(page, LONG_AGO);
	await expect(from(page)).toHaveValue("1 Jan 2020");
	await expect(to(page)).toHaveValue("29 Feb 2020");
	await expect(page.locator("dl > div")).toHaveText([
		"Net100.00 PLN",
		"VAT23.00 PLN",
		"Gross123.00 PLN",
		"Invoices1",
	]);
	const months = "Net sales by month";
	await expect(cellsOf(page, months, /January 2020/)).toHaveText(["January 2020", "100.00 PLN"]);
	await expect(cellsOf(page, months, /February 2020/)).toHaveText(["February 2020", "0.00 PLN"]);
	await expect(cellsOf(page, "Largest customers", OVERDUE.buyerName).last()).toHaveText(
		"100.00 PLN",
	);
	await expect(cellsOf(page, "Largest products", "Services").last()).toHaveText("100.00 PLN");
	await expect(cellsOf(page, "Largest products", "Total").last()).toHaveText("100.00 PLN");
	await expect(page.getByText("Others")).toHaveCount(0);
});

test("the current month has what was sold today", async ({ page }) => {
	const customer = await addCustomer({ name: `Hotel ${randomUUID()}` });
	const category = await addCategory({ name: `Lamps ${randomUUID()}` });
	// Expensive, so it is among the largest ones whatever other tests sell.
	const lamp = await addProduct({ name: "Lamp", category, stock: 100, price: "99999.99" });
	const lines = [{ productId: lamp.id, quantity: 100, discount: "" }];
	await addOrderInvoice(await addOrder({ customer, lines }), "sent");
	await open(page, "/reports/sales");

	const today = dayFromToday(0);
	await expect(from(page)).toHaveValue(new RegExp(`^1 .* ${today.slice(0, 4)}$`));
	await expect(page.getByRole("link", { name: "This month" })).toHaveAttribute(
		"aria-current",
		"true",
	);
	await expect(cellsOf(page, "Largest products", lamp.sku)).toHaveText([
		`Lamp ${lamp.sku}`,
		"100",
		"9,999,999.00 PLN",
	]);
	await page.getByRole("link", { name: customer.name }).click();
	await expect(page.getByRole("heading", { level: 1 })).toHaveText(customer.name);
});

test("a period is typed, kept in the address and comes back with Back", async ({ page }) => {
	await open(page, LONG_AGO);
	await from(page).fill("3.01.2020");
	await to(page).fill("31 Jan 2020");
	await show(page).click();
	await expect(page).toHaveURL("/reports/sales?from=2020-01-03&to=2020-01-31");
	await expect(page.getByText("Nothing was sold in this period.")).toBeVisible();
	await expect(show(page)).toBeFocused();

	await page.goBack();
	await expect(from(page)).toHaveValue("1 Jan 2020");
	await expect(cellsOf(page, "Largest customers", OVERDUE.buyerName).last()).toBeVisible();

	await page.getByRole("link", { name: "This year" }).click();
	await expect(from(page)).toHaveValue(`1 Jan ${dayFromToday(0).slice(0, 4)}`);
});

test("explains a wrong period at its field", async ({ page }) => {
	await open(page, LONG_AGO);
	await from(page).fill("soon");
	await show(page).click();
	await expect(from(page)).toHaveAccessibleDescription("Enter a full date, e.g. 23 Oct 2026.");
	await expect(from(page)).toBeFocused();
	await expect(page).toHaveURL(LONG_AGO);

	await from(page).fill("1 Jan 2020");
	await to(page).fill("1 Jan 2021");
	await show(page).click();
	await expect(to(page)).toHaveAccessibleDescription(/1 to 366 days/);
	await expect(page.getByRole("table")).toHaveCount(0);

	await to(page).fill("31 Dec 2020");
	await show(page).click();
	await expect(page.getByRole("table", { name: "Net sales by month" })).toBeVisible();
	await expect(to(page)).toHaveAccessibleDescription("");
});

test("a wrong day in the address gives the current month", async ({ page }) => {
	await open(page, "/reports/sales?from=2020-02-31&to=2020-03-31");
	await expect(page.getByRole("link", { name: "This month" })).toHaveAttribute(
		"aria-current",
		"true",
	);
});
