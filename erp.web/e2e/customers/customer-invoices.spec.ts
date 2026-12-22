import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import type { Role } from "../../src/api/generated/models";
import { addPerson } from "../support/accounts";
import { addCustomer } from "../support/customers";
import { addInvoice, addOrderInvoice, dayFromToday, dayText } from "../support/invoices";
import { addOrder } from "../support/orders";
import { SignInScreen } from "../support/SignInScreen";

const ownName = (name: string) => `${name} ${randomUUID().slice(0, 8)}`;

const invoices = (page: Page) => {
	const section = page.getByRole("region", { name: "Latest invoices" });
	return {
		section,
		rows: section.getByRole("table", { name: "Invoices" }).locator("tbody tr"),
		all: section.getByRole("link", { name: "All invoices of this customer" }),
		add: section.getByRole("link", { name: "New invoice" }),
	};
};

async function open(page: Page, address: string, role: Role = "finance") {
	await page.goto(address);
	await new SignInScreen(page).signIn(await addPerson(role));
	await expect(invoices(page).section).toBeVisible();
}

test("shows the five newest invoices of the customer and leads to all of them", async ({
	page,
}) => {
	const customer = await addCustomer({ name: ownName("Biuro") });
	await addInvoice({ customer: await addCustomer({ name: ownName("Other") }), status: "sent" });
	const numbers: string[] = [];
	for (let i = 0; i < 5; i++) {
		numbers.unshift((await addInvoice({ customer, status: "sent" })).number);
	}
	const order = await addOrder({ customer });
	const newest = await addOrderInvoice(order, "paid");
	const { rows, all } = invoices(page);
	await open(page, `/customers/${customer.id}`);

	await expect(rows.getByRole("link")).toHaveText([newest.number, ...numbers.slice(0, 4)]);
	await expect(rows.first().getByRole("cell")).toHaveText([
		newest.number,
		order.number,
		dayText(dayFromToday(0)),
		dayText(dayFromToday(14)),
		"Paid",
		"159.89 PLN",
	]);
	await all.click();
	await expect(page).toHaveURL(`/invoices?customerId=${customer.id}`);
	await expect(page.getByText(`Only invoices of ${customer.name}`)).toBeVisible();
	await expect(page.getByRole("table", { name: "Invoices" }).locator("tbody tr")).toHaveCount(6);
});

test("a new invoice starts with this customer and is then on the card", async ({ page }) => {
	const customer = await addCustomer({ name: ownName("Biuro") });
	const { section, add, rows } = invoices(page);
	await open(page, `/customers/${customer.id}`);
	await expect(section).toContainText("This customer has no invoices yet.");

	await add.click();
	await expect(page.locator("h1")).toHaveText("New invoice");
	await expect(page.getByRole("button", { name: `Remove ${customer.name}` })).toBeVisible();
	await page.getByRole("textbox", { name: "Name of line 1" }).fill("Dojazd");
	await page.getByRole("textbox", { name: /^Net unit price/ }).fill("50");
	await page.getByRole("button", { name: "Create draft" }).click();
	await expect(page.locator("h1")).toHaveText("Draft invoice");
	await page.getByRole("link", { name: customer.name }).click();
	await expect(rows).toHaveCount(1);
	await expect(rows).toContainText("Draft");
});

test("an inactive customer and sales get no new invoices", async ({ page }) => {
	const inactive = await addCustomer({ name: ownName("Biuro"), inactive: true });
	const customer = await addCustomer({ name: ownName("Biuro") });
	await addInvoice({ customer });
	const { rows, section, add } = invoices(page);
	await open(page, `/customers/${inactive.id}`);
	await expect(section).toContainText("no invoices yet");
	await expect(add).toHaveCount(0);

	await page.context().clearCookies();
	await open(page, `/customers/${customer.id}`, "sales");
	await expect(rows).toHaveCount(1);
	await expect(add).toHaveCount(0);
});

test("on a phone each invoice is a card without the name of the customer", async ({ page }) => {
	await page.setViewportSize({ width: 360, height: 740 });
	const customer = await addCustomer({ name: ownName("Biuro") });
	const { number } = await addInvoice({ customer, status: "sent" });
	await open(page, `/customers/${customer.id}`);

	const card = page.getByRole("list", { name: "Invoices" }).getByRole("listitem");
	await expect(card).toHaveCount(1);
	for (const text of [number, "Sent", "123.00 PLN"]) {
		await expect(card).toContainText(text);
	}
	await expect(card).not.toContainText(customer.name);
});
