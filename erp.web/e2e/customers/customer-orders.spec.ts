import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import { addPerson } from "../support/accounts";
import { addCustomer } from "../support/customers";
import { addOrder } from "../support/orders";
import { SignInScreen } from "../support/SignInScreen";

const ownName = (name: string) => `${name} ${randomUUID().slice(0, 8)}`;

const orders = (page: Page) => {
	const section = page.getByRole("region", { name: "Latest orders" });
	return {
		section,
		rows: section.getByRole("table", { name: "Orders" }).locator("tbody tr"),
		all: section.getByRole("link", { name: "All orders of this customer" }),
		add: section.getByRole("link", { name: "New order" }),
	};
};

async function open(page: Page, address: string, role: "sales" | "finance" = "sales") {
	await page.goto(address);
	await new SignInScreen(page).signIn(await addPerson(role));
	await expect(orders(page).section).toBeVisible();
}

test("shows the five newest orders of the customer and leads to all of them", async ({ page }) => {
	const customer = await addCustomer({ name: ownName("Biuro") });
	await addOrder({ customer: await addCustomer({ name: ownName("Other") }) });
	const numbers: string[] = [];
	for (let i = 0; i < 6; i++) {
		numbers.unshift((await addOrder({ customer })).number);
	}
	const { rows, all } = orders(page);
	await open(page, `/customers/${customer.id}`);

	await expect(rows.getByRole("link")).toHaveText(numbers.slice(0, 5));
	await expect(rows.first().getByRole("cell")).toHaveText([
		numbers[0] ?? "",
		/^\d{1,2} [A-Z][a-z]{2} \d{4}, \d{2}:\d{2}$/,
		"Pending",
		"129.99 PLN",
	]);
	await all.click();
	await expect(page).toHaveURL(`/orders?customerId=${customer.id}`);
	await expect(page.getByText(`Only orders of ${customer.name}`)).toBeVisible();
	await expect(page.getByRole("table", { name: "Orders" }).locator("tbody tr")).toHaveCount(6);
});

test("a new order starts with this customer", async ({ page }) => {
	const customer = await addCustomer({ name: ownName("Biuro") });
	const { section, add } = orders(page);
	await open(page, `/customers/${customer.id}`);
	await expect(section).toContainText("This customer has no orders yet.");

	await add.click();
	await expect(page.locator("h1")).toHaveText("New order");
	await expect(page.getByRole("button", { name: `Remove ${customer.name}` })).toBeVisible();
});

test("an inactive customer and finance get no new orders", async ({ page }) => {
	const inactive = await addCustomer({ name: ownName("Biuro"), inactive: true });
	const customer = await addCustomer({ name: ownName("Biuro") });
	await addOrder({ customer });
	const { rows, section, add } = orders(page);
	await open(page, `/customers/${inactive.id}`);
	await expect(section).toContainText("no orders yet");
	await expect(add).toHaveCount(0);

	await page.context().clearCookies();
	await open(page, `/customers/${customer.id}`, "finance");
	await expect(rows).toHaveCount(1);
	await expect(add).toHaveCount(0);
});

test("on a phone each order is a card without the name of the customer", async ({ page }) => {
	await page.setViewportSize({ width: 360, height: 740 });
	const customer = await addCustomer({ name: ownName("Biuro") });
	const { number } = await addOrder({ customer, status: "shipped" });
	await open(page, `/customers/${customer.id}`);

	const card = page.getByRole("list", { name: "Orders" }).getByRole("listitem");
	await expect(card).toHaveCount(1);
	for (const text of [number, "Shipped", "129.99 PLN"]) {
		await expect(card).toContainText(text);
	}
	await expect(card).not.toContainText(customer.name);
});
