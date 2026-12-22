import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import type { Role } from "../../src/api/generated/models";
import { addPerson, send, signIn } from "../support/accounts";
import { addCategory, addProduct, adjustStock, changeProduct } from "../support/catalog";
import { addCustomer } from "../support/customers";
import { inEuro, withoutExchangeRate } from "../support/exchangeRates";
import { SignInScreen } from "../support/SignInScreen";
import { ADMIN } from "../support/settings";

const ownName = (name: string) => `${name} ${randomUUID().slice(0, 8)}`;

const form = (page: Page) => ({
	heading: page.locator("h1"),
	customer: page.getByRole("combobox", { name: "Customer" }),
	currency: page.getByRole("combobox", { name: "Currency" }),
	product: page.getByRole("combobox", { name: "Add product" }),
	// A closed list of the browser has options too.
	option: page.getByRole("listbox").getByRole("option"),
	delivery: (name: string) => page.getByRole("radio", { name }),
	lines: page.getByRole("list", { name: "Products" }).getByRole("listitem"),
	quantity: (name: string) => page.getByRole("textbox", { name: `Quantity of ${name}` }),
	discount: (name: string) => page.getByRole("textbox", { name: `Discount % of ${name}` }),
	total: page.getByRole("status").filter({ hasText: "Net total" }),
	create: page.getByRole("button", { name: "Create order" }),
	question: page.getByRole("alertdialog"),
	alert: page.getByRole("alert"),
});

async function open(page: Page, address = "/orders/new", role: Role = "sales") {
	await page.goto(address);
	await new SignInScreen(page).signIn(await addPerson(role));
	await expect(page.getByRole("navigation", { name: "Main" })).toBeVisible();
}

async function addGoods(stock = 100) {
	const name = ownName("Lampa");
	return addProduct({ name, category: await addCategory({ name }), stock });
}

async function choose(page: Page, field: "customer" | "product", text: string) {
	const { option, ...fields } = form(page);
	await fields[field].fill(text);
	await expect(option).toHaveCount(1);
	await option.click();
}

test("orders goods with a discount and takes them from stock", async ({ page }) => {
	const lamp = await addGoods();
	const customer = await addCustomer({ name: ownName("Biuro Plus") });
	const { heading, lines, quantity, discount, total, create } = form(page);
	await open(page, "/orders");
	await page.getByRole("link", { name: "New order" }).click();
	await expect(heading).toHaveText("New order");

	await choose(page, "customer", customer.name);
	await expect(page.getByText("30-001 Kraków")).toBeVisible();
	await choose(page, "product", lamp.sku);
	await expect(quantity(lamp.name)).toBeFocused();
	await expect(total).toHaveText("Net total129.99 PLN");
	await page.keyboard.type("30");
	await discount(lamp.name).fill("10");
	await expect(total).toHaveText("Net total3,509.73 PLN");
	await expect(lines).toContainText("100 in stock");
	await create.click();

	await expect(heading).toHaveText(/^SO-\d{4}-\d{5}$/);
	const number = await heading.textContent();
	const notice = page.getByText(`Order ${number} created`);
	await expect(notice).toBeVisible();
	await expect(page.getByText("3,509.73").first()).toBeVisible();

	// The message is about what has just happened, so it does not come back.
	await page.reload();
	await expect(heading).toHaveText(number ?? "");
	await expect(notice).toHaveCount(0);

	await page.goto(`/products/${lamp.id}`);
	const movement = page.getByRole("table", { name: "Movements" }).locator("tbody tr").first();
	await expect(movement).toContainText("−30");
	await expect(movement.getByRole("link")).toHaveText(number ?? "");
	await expect(
		page.getByText("70", { exact: true }).filter({ visible: true }).first(),
	).toBeVisible();
});

test("orders in EUR at the rate of the day", async ({ page }) => {
	const lamp = await addGoods();
	const customer = await addCustomer({ name: ownName("Bürobedarf") });
	const { heading, currency, product, option, lines, quantity, total, create } = form(page);
	const rateText = page.getByText(
		/^1 EUR = 4\.\d{4} PLN, NBP table \d{3}\/A\/NBP\/\d{4} of \d{1,2} [A-Z][a-z]{2} \d{4}$/,
	);
	await open(page, `/orders/new?customerId=${customer.id}`);
	await expect(currency).toHaveValue("PLN");
	await choose(page, "product", lamp.sku);
	await quantity(lamp.name).fill("3");
	await expect(total).toHaveText("Net total389.97 PLN");
	await expect(rateText).toHaveCount(0);

	await currency.selectOption("EUR");
	await expect(total).toContainText("EUR");
	const [, rate = ""] = /= ([\d.]+) PLN/.exec((await rateText.textContent()) ?? "") ?? [];
	const price = inEuro("129.99", rate);
	const net = `${(Number(price) * 3).toFixed(2)} EUR`;
	await expect(total).toHaveText(`Net total${net}`);
	await expect(lines).toContainText(`${price} EUR`);
	await expect(lines).not.toContainText("PLN");
	await expect(quantity(lamp.name)).toHaveValue("3");
	// The price in the catalog is not the one of this order.
	await product.fill(lamp.sku);
	await expect(option).toHaveCount(1);
	await expect(option).not.toContainText("PLN");
	await product.press("Escape");
	await create.click();

	await expect(heading).toHaveText(/^SO-/);
	await expect(rateText).toBeVisible();
	await expect(page.getByText(net).filter({ visible: true }).first()).toBeVisible();
	await page.goto(`/orders?customerId=${customer.id}`);
	await expect(page.getByRole("table", { name: "Orders" })).toContainText(net);
});

test("without a rate waits with an order in EUR and keeps what was typed", async ({ page }) => {
	const lamp = await addGoods();
	const customer = await addCustomer({ name: ownName("Biuro") });
	const { heading, currency, quantity, total, create, alert } = form(page);
	await open(page, `/orders/new?customerId=${customer.id}`);
	await choose(page, "product", lamp.sku);
	await quantity(lamp.name).fill("3");
	await expect(total).toHaveText("Net total389.97 PLN");
	const bringBack = await withoutExchangeRate(page, lamp);

	await currency.selectOption("EUR");
	await expect(alert).toContainText("There is no exchange rate for today yet");
	await expect(total).toHaveText("Net total–");
	await expect(create).toBeDisabled();
	await currency.selectOption("PLN");
	await expect(alert).toHaveCount(0);
	await expect(total).toHaveText("Net total389.97 PLN");

	await currency.selectOption("EUR");
	await expect(alert).toBeVisible();
	await bringBack();
	await page.getByRole("button", { name: "Count again" }).click();
	await expect(total).toContainText("EUR");
	await expect(quantity(lamp.name)).toHaveValue("3");
	await create.click();
	await expect(heading).toHaveText(/^SO-/);
});

test("says when the price changed between the total and the order", async ({ page }) => {
	const lamp = await addGoods();
	const customer = await addCustomer({ name: ownName("Biuro") });
	const { heading, total, create, alert } = form(page);
	await open(page, `/orders/new?customerId=${customer.id}`);
	await choose(page, "product", lamp.sku);
	await expect(total).toHaveText("Net total129.99 PLN");

	await changeProduct(lamp, { price: { amount: "150.00", currency: "PLN" } });
	await create.click();
	await expect(heading).toHaveText(/^SO-/);
	await expect(alert).toContainText("was created for 150.00 PLN instead of 129.99 PLN");
});

test("marks a line above the stock before and after the refusal, and keeps what was typed", async ({
	page,
}) => {
	const [lamp, chair, desk] = [await addGoods(10), await addGoods(10), await addGoods(10)];
	const customer = await addCustomer({ name: ownName("Biuro") });
	const { heading, lines, quantity, discount, total, create } = form(page);
	await open(page, `/orders/new?customerId=${customer.id}`);
	for (const { sku } of [lamp, chair, desk]) {
		await choose(page, "product", sku);
	}
	await quantity(lamp.name).fill("11");
	await expect(lines.nth(0)).toContainText("Only 10 in stock.");
	await quantity(lamp.name).fill("10");
	await expect(lines.nth(0)).not.toContainText("Only");
	await quantity(chair.name).fill("5");
	await quantity(desk.name).fill("5");
	await discount(desk.name).fill("2,5");
	await expect(total).toHaveText("Net total2,583.55 PLN");

	// Somebody else sells them in the meantime.
	await adjustStock(chair, -7, "Sold");
	await adjustStock(desk, -10, "Sold");
	await create.click();
	await expect(lines.nth(1)).toContainText("Only 3 in stock.");
	await expect(lines.nth(2)).toContainText("Out of stock.");
	await expect(lines.nth(0)).not.toContainText("Only");
	await expect(quantity(chair.name)).toBeFocused();
	await expect(quantity(chair.name)).toHaveAttribute("aria-invalid", "true");
	await expect(quantity(chair.name)).toHaveValue("5");
	await expect(discount(desk.name)).toHaveValue("2,5");

	await quantity(chair.name).fill("3");
	await page.getByRole("button", { name: `Remove ${desk.name}` }).click();
	await expect(lines).toHaveCount(2);
	await create.click();
	await expect(heading).toHaveText(/^SO-/);
});

test("shows which product is no longer sold", async ({ page }) => {
	const [lamp, chair] = [await addGoods(), await addGoods()];
	const customer = await addCustomer({ name: ownName("Biuro") });
	const { lines, total, create, alert } = form(page);
	await open(page, `/orders/new?customerId=${customer.id}`);
	await choose(page, "product", lamp.sku);
	await choose(page, "product", chair.sku);
	await expect(total).toHaveText("Net total259.98 PLN");

	await send(await signIn(ADMIN), "POST", `/api/products/${chair.id}/deactivate`, { version: 1 });
	await create.click();
	await expect(alert).toContainText("One of the products is no longer sold.");
	await expect(lines.nth(1)).toContainText("This product is no longer sold. Remove it.");
	await expect(lines.nth(0)).not.toContainText("no longer sold");
});

const berlin = { street: "Hafenstraße 12", postalCode: "10115", city: "Berlin" };

test("sends the goods of a company to its address in another EU country", async ({ page }) => {
	const lamp = await addGoods();
	const customer = await addCustomer({
		name: ownName("Bürobedarf Nord"),
		address: { ...berlin, country: "DE" },
	});
	const { heading, delivery, total, create } = form(page);
	await open(page, `/orders/new?customerId=${customer.id}`);
	await expect(delivery("Address of the customer")).toBeChecked();
	await expect(page.getByText("Germany")).toBeVisible();
	await choose(page, "product", lamp.sku);
	await expect(total).toHaveText("Net total129.99 PLN");
	await create.click();

	await expect(heading).toHaveText(/^SO-/);
	await expect(page.getByText("Hafenstraße 12")).toContainText("Germany");
});

test("a company chooses another address from the countries of the EU", async ({ page }) => {
	const lamp = await addGoods();
	const swiss = await addCustomer({
		name: ownName("Büro"),
		address: { street: "Seestrasse 1", postalCode: "8001", city: "Zürich", country: "CH" },
	});
	const { heading, delivery, create } = form(page);
	const country = page.getByRole("combobox", { name: "Country" });
	await open(page, `/orders/new?customerId=${swiss.id}`);
	await choose(page, "product", lamp.sku);
	await expect(delivery("Address of the customer")).toBeDisabled();
	await expect(page.getByText("we deliver only in the EU")).toBeVisible();

	await create.click();
	await expect(page.getByText("Choose where the goods go.")).toBeVisible();
	await expect(delivery("Another address in the EU")).toBeFocused();
	await page.keyboard.press("Space");
	await expect(country).toHaveValue("PL");
	await expect(country.getByRole("option")).toHaveCount(27);
	await create.click();
	await expect(page.getByText("This field is required.")).toHaveCount(3);
	const street = page.getByRole("textbox", { name: "Street" });
	await expect(street).toBeFocused();
	await street.fill(berlin.street);
	await page.getByRole("textbox", { name: "Postal code" }).fill(berlin.postalCode);
	await page.getByRole("textbox", { name: "City" }).fill(berlin.city);
	await expect(page.getByText("This field is required.")).toHaveCount(0);

	// The API checks the format of a Polish postal code.
	await create.click();
	await expect(page.getByRole("textbox", { name: "Postal code" })).toBeFocused();
	await country.selectOption("DE");
	await create.click();
	await expect(heading).toHaveText(/^SO-/);
	await expect(page.getByText("Hafenstraße 12")).toContainText("Germany");
});

test("a person gets the goods in Poland or picks them up", async ({ page }) => {
	const lamp = await addGoods();
	const person = await addCustomer({
		kind: "person",
		name: ownName("Emma Peeters"),
		address: { street: "Rue Haute 1", postalCode: "1000", city: "Bruxelles", country: "BE" },
	});
	const { heading, delivery, create } = form(page);
	await open(page, `/orders/new?customerId=${person.id}`);
	await choose(page, "product", lamp.sku);
	await expect(delivery("Address of the customer")).toBeDisabled();
	await expect(page.getByText("we deliver to private persons only in Poland")).toBeVisible();
	await delivery("Another address in Poland").check();
	await expect(page.getByRole("textbox", { name: "Street" })).toBeVisible();
	await expect(page.getByRole("combobox", { name: "Country" })).toHaveCount(0);

	await delivery("Pickup from our warehouse").check();
	await create.click();
	await expect(heading).toHaveText(/^SO-/);
	await expect(page.getByText("Pickup at")).toBeVisible();
});

test("an order sent again after a lost answer is still one order", async ({ page }) => {
	const lamp = await addGoods();
	const customer = await addCustomer({ name: ownName("Biuro") });
	const { heading, total, create, alert } = form(page);
	await open(page, `/orders/new?customerId=${customer.id}`);
	await choose(page, "product", lamp.sku);
	await expect(total).toHaveText("Net total129.99 PLN");

	let lost = false;
	await page.route("**/_serverFn/**", async (route) => {
		if (lost) {
			return route.continue();
		}
		lost = true;
		await route.fetch();
		await route.abort();
	});
	await create.click();
	await expect(alert).toContainText("Something went wrong");
	await create.click();
	await expect(heading).toHaveText(/^SO-/);

	await page.goto(`/orders?customerId=${customer.id}`);
	await expect(page.getByRole("table", { name: "Orders" }).locator("tbody tr")).toHaveCount(1);
});

test("an order changed after a lost answer leads to the list", async ({ page }) => {
	const lamp = await addGoods();
	const customer = await addCustomer({ name: ownName("Biuro") });
	const { quantity, total, create, alert } = form(page);
	await open(page, `/orders/new?customerId=${customer.id}`);
	await choose(page, "product", lamp.sku);
	await expect(total).toHaveText("Net total129.99 PLN");

	await page.route(
		"**/_serverFn/**",
		async (route) => {
			await route.fetch();
			await route.abort();
		},
		{ times: 1 },
	);
	await create.click();
	await expect(alert).toContainText("Something went wrong");
	await quantity(lamp.name).fill("2");
	await create.click();
	await expect(alert).toContainText("already saved with other data");
	await expect(alert.getByRole("link", { name: "Go to orders" })).toBeVisible();
});

test("asks before typed data is lost", async ({ page }) => {
	const lamp = await addGoods();
	const { heading, lines, question } = form(page);
	const orders = page
		.getByRole("navigation", { name: "Main" })
		.getByRole("link", { name: "Orders" });
	await open(page);
	await orders.click();
	await expect(heading).toHaveText("Orders");

	await page.goBack();
	await expect(heading).toHaveText("New order");
	await choose(page, "product", lamp.sku);
	await orders.click();
	await expect(question).toContainText("Discard this order?");
	await question.getByRole("button", { name: "Keep editing" }).click();
	await expect(question).toHaveCount(0);
	await expect(lines).toHaveCount(1);

	await orders.click();
	await question.getByRole("button", { name: "Discard" }).click();
	await expect(heading).toHaveText("Orders");
});

test("is filled in without a mouse, and Enter in a field does not order", async ({ page }) => {
	const lamp = await addGoods();
	const customer = await addCustomer({ name: ownName("Biuro") });
	const { keyboard } = page;
	const { heading, customer: field, product, option, lines, quantity, total } = form(page);
	await open(page);

	await field.focus();
	await keyboard.type(customer.name);
	await expect(option).toHaveCount(1);
	await keyboard.press("Enter");
	await expect(page.getByRole("button", { name: `Remove ${customer.name}` })).toBeVisible();
	await keyboard.press("Enter");
	await product.focus();
	await keyboard.type(lamp.sku);
	await expect(option).toHaveCount(1);
	await keyboard.press("Enter");
	await expect(quantity(lamp.name)).toBeFocused();
	await keyboard.type("4");
	await keyboard.press("Enter");
	await expect(total).toHaveText("Net total519.96 PLN");
	await expect(heading).toHaveText("New order");

	// The same product again leads to its line.
	await product.focus();
	await keyboard.type(lamp.sku);
	await expect(option).toHaveCount(1);
	await keyboard.press("Enter");
	await expect(quantity(lamp.name)).toBeFocused();
	await expect(quantity(lamp.name)).toHaveValue("4");
	await expect(lines).toHaveCount(1);

	// Discount, removal, the next product and its choices, and then the order.
	for (let i = 0; i < 4; i++) {
		await keyboard.press("Tab");
	}
	await expect(page.getByRole("button", { name: "Create order" })).toBeFocused();
	await keyboard.press("Enter");
	await expect(heading).toHaveText(/^SO-/);
});

test("nothing is sent until all errors are corrected", async ({ page }) => {
	const lamp = await addGoods();
	const { customer, product, quantity, discount, total, create } = form(page);
	await open(page);
	await create.click();
	await expect(page.getByText("This field is required.")).toHaveCount(1);
	await expect(page.getByText("Add at least one product.")).toBeVisible();
	await expect(customer).toBeFocused();

	await choose(page, "product", lamp.sku);
	await expect(page.getByText("Add at least one product.")).toHaveCount(0);
	await quantity(lamp.name).fill("0");
	await discount(lamp.name).fill("101");
	await expect(page.getByText("out of the allowed range")).toBeVisible();
	await expect(page.getByText("A discount is from 0 to 100 percent")).toBeVisible();
	await expect(total).toHaveText("Net total–");
	await expect(product).toHaveValue("");
});

test("only a person who may order can open it", async ({ page }) => {
	const customer = await addCustomer({ name: ownName("Biuro"), inactive: true });
	await open(page, "/orders", "finance");
	await expect(page.locator("h1")).toHaveText("Orders");
	await expect(page.getByRole("link", { name: "New order" })).toHaveCount(0);
	await page.goto(`/orders/new?customerId=${customer.id}`);
	await expect(page.locator("h1")).toHaveText(/no access/);
});

test("does not start with an inactive customer", async ({ page }) => {
	const customer = await addCustomer({ name: ownName("Biuro"), inactive: true });
	await open(page, `/orders/new?customerId=${customer.id}`);
	await expect(form(page).customer).toHaveValue("");
	await expect(page.getByRole("button", { name: /^Remove/ })).toHaveCount(0);
});
