import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import type { Role } from "../../src/api/generated/models";
import { addPerson } from "../support/accounts";
import { addCategory, addProduct, deactivateProduct } from "../support/catalog";
import { addPurchase, changePurchase, movePurchase } from "../support/purchases";
import { SignInScreen } from "../support/SignInScreen";
import { addSupplier, deactivateSupplier } from "../support/suppliers";

const ownName = (name: string) => `${name} ${randomUUID().slice(0, 8)}`;

const form = (page: Page) => ({
	heading: page.locator("h1"),
	supplier: page.getByRole("combobox", { name: "Supplier" }),
	currency: page.getByRole("combobox", { name: "Currency" }),
	product: page.getByRole("combobox", { name: "Add product" }),
	option: page.getByRole("listbox").getByRole("option"),
	lines: page.getByRole("list", { name: "Products" }).getByRole("listitem"),
	quantity: (product: string) => page.getByRole("textbox", { name: `Quantity of ${product}` }),
	price: (product: string) => page.getByRole("textbox", { name: `Net unit price of ${product}` }),
	remove: (name: string) => page.getByRole("button", { name: `Remove ${name}` }),
	total: page.getByRole("status").filter({ hasText: "Net total" }),
	create: page.getByRole("button", { name: "Create draft" }),
	save: page.getByRole("button", { name: "Save" }),
	question: page.getByRole("alertdialog"),
	alert: page.getByRole("alert"),
	rows: page.getByRole("table", { name: "Products" }).locator("tbody tr"),
});

async function open(page: Page, address = "/purchases/new", role: Role = "purchasing") {
	await page.goto(address);
	await new SignInScreen(page).signIn(await addPerson(role));
	await expect(page.getByRole("navigation", { name: "Main" })).toBeVisible();
}

/** Every product costs 80.00 PLN in the catalog. */
const addGoods = async (name: string) =>
	addProduct({ name: ownName(name), category: await addCategory({ name: ownName("Biuro") }) });

async function choose(page: Page, { sku }: { sku: string }) {
	const { product, option } = form(page);
	// Until the page works, the button that shows the choices has the same role.
	await expect(product).toHaveCount(1);
	await product.fill(sku);
	await expect(option).toHaveCount(1);
	await option.click();
}

/** The API gets the next request, but its answer is lost on the way. */
const loseAnswer = (page: Page) =>
	page.route(
		"**/_serverFn/**",
		async (route) => {
			await route.fetch();
			await route.abort();
		},
		{ times: 1 },
	);

test("makes a purchase with the prices of the supplier", async ({ page }) => {
	const supplier = await addSupplier({ name: ownName("Hurt") });
	const lamp = await addGoods("Lampa");
	const chair = await addGoods("Krzesło");
	const { heading, option, lines, quantity, price, total, create, rows, ...fields } = form(page);
	await open(page, "/purchases");
	await page.getByRole("link", { name: "New purchase" }).click();
	await expect(heading).toHaveText("New purchase");

	await fields.supplier.fill(supplier.name);
	await option.click();
	await fields.product.fill(lamp.sku);
	await expect(option).toContainText("80.00 PLN");
	await option.click();
	await expect(quantity(lamp.name)).toBeFocused();
	await expect(price(lamp.name)).toHaveValue("80.00");
	await quantity(lamp.name).fill("100");
	await expect(total).toHaveText("Net total8,000.00 PLN");
	await choose(page, chair);
	await price(chair.name).fill("199,99");
	await quantity(chair.name).fill("10");
	await expect(lines.nth(1)).toContainText("1,999.90 PLN");
	await expect(total).toHaveText("Net total9,999.90 PLN");
	await price(chair.name).fill("200");
	await expect(total).toContainText("10,000.00 PLN");
	await expect(total).toContainText("Someone else has to approve such a large amount.");

	// The same product again only shows its line.
	await choose(page, lamp);
	await expect(lines).toHaveCount(2);
	await expect(quantity(lamp.name)).toBeFocused();
	await create.click();

	await expect(heading).toHaveText(/^PO-\d{4}-\d{5}$/);
	await expect(rows).toHaveCount(2);
	await expect(rows.nth(1)).toContainText("200.00 PLN");
	await expect(page.getByText("10,000.00 PLN")).toBeVisible();
	// The way back leads to the list and not to an empty form.
	await page.goBack();
	await expect(heading).toHaveText("Purchases");
});

test("makes a purchase in EUR and keeps the typed prices", async ({ page }) => {
	const supplier = await addSupplier({ name: ownName("Nordlicht") });
	const [lamp, chair] = [await addGoods("Lampa"), await addGoods("Krzesło")];
	const { heading, option, currency, quantity, price, total, create, save, ...fields } = form(page);
	await open(page, `/purchases/new?supplierId=${supplier.id}`);
	await expect(currency).toHaveValue("PLN");
	await choose(page, lamp);
	await price(lamp.name).fill("30");
	await choose(page, chair);
	await expect(price(chair.name)).toHaveValue("80.00");

	// 80.00 from the catalog must not become 80.00 EUR.
	await currency.selectOption("EUR");
	await expect(price(lamp.name)).toHaveValue("30");
	await expect(price(chair.name)).toHaveValue("");
	await expect(fields.lines).not.toContainText(["PLN", "PLN"]);
	await currency.selectOption("PLN");
	await expect(price(chair.name)).toHaveValue("80.00");
	await expect(total).toHaveText("Net total110.00 PLN");

	await currency.selectOption("EUR");
	await fields.product.fill(lamp.sku);
	await expect(option).toHaveCount(1);
	await expect(option).not.toContainText("PLN");
	await fields.product.press("Escape");
	await create.click();
	await expect(price(chair.name)).toHaveAccessibleDescription(/This field is required/);
	await fields.remove(chair.name).click();
	await expect(total).toHaveText("Net total30.00 EUR");
	// The rate is never below 4, so this is over 10,000 PLN.
	await quantity(lamp.name).fill("100");
	await expect(total).toContainText("At the exchange rate for today, someone else has to approve");
	await create.click();
	await expect(heading).toHaveText(/^PO-/);
	await expect(page.getByText("Net total3,000.00 EUR")).toBeVisible();
	await expect(page.getByText("Net total in PLN")).toHaveCount(0);

	await page.getByRole("link", { name: "Edit" }).click();
	await expect(currency).toHaveValue("EUR");
	await quantity(lamp.name).fill("10");
	await save.click();
	await expect(page.getByText("Net total300.00 EUR")).toBeVisible();
});

test("nothing is sent until all errors are corrected", async ({ page }) => {
	const supplier = await addSupplier({ name: ownName("Hurt") });
	const lamp = await addGoods("Lampa");
	const { heading, option, quantity, price, total, create, remove, ...fields } = form(page);
	await open(page);
	await create.click();
	await expect(fields.supplier).toBeFocused();
	await expect(fields.supplier).toHaveAccessibleDescription(/This field is required/);
	await expect(fields.product).toHaveAccessibleDescription(/Add at least one product/);

	await fields.supplier.fill(supplier.name);
	await option.click();
	await choose(page, lamp);
	await quantity(lamp.name).fill("0");
	await price(lamp.name).fill("1.234");
	await create.click();
	await expect(quantity(lamp.name)).toBeFocused();
	await expect(quantity(lamp.name)).toHaveAccessibleDescription(/out of the allowed range/);
	await expect(price(lamp.name)).toHaveAccessibleDescription(/wrong format/);
	await expect(total).toHaveText("Net total–");

	await remove(lamp.name).click();
	await expect(fields.product).toBeFocused();
	await expect(page.getByText("Add at least one product.")).toBeVisible();
	await choose(page, lamp);
	await price(lamp.name).fill("0");
	await create.click();
	await expect(heading).toHaveText(/^PO-/);
});

test("keeps what was typed when the supplier or a product is refused", async ({ page }) => {
	const supplier = await addSupplier({ name: ownName("Hurt") });
	const other = await addSupplier({ name: ownName("Fabryka") });
	const lamp = await addGoods("Lampa");
	const chair = await addGoods("Krzesło");
	const fields = form(page);
	const { heading, option, lines, quantity, price, create, remove, alert } = fields;
	await open(page, `/purchases/new?supplierId=${supplier.id}`);
	await expect(remove(supplier.name)).toBeVisible();
	await choose(page, lamp);
	await price(lamp.name).fill("75,50");
	await choose(page, chair);
	await deactivateSupplier(supplier);
	await create.click();
	await expect(fields.supplier).toBeFocused();
	await expect(fields.supplier).toHaveAccessibleDescription(/This supplier is inactive/);
	await expect(price(lamp.name)).toHaveValue("75,50");

	await fields.supplier.fill(other.name);
	await option.click();
	await deactivateProduct(chair);
	await create.click();
	await expect(alert).toContainText("One of the products is no longer sold.");
	await expect(lines.nth(1)).toContainText("This product is no longer sold. Remove it.");
	await expect(lines.first()).not.toContainText("no longer sold");
	await expect(quantity(chair.name)).toHaveValue("1");
	await remove(chair.name).click();
	await create.click();
	await expect(heading).toHaveText(/^PO-/);
	await expect(page.getByRole("link", { name: other.name })).toBeVisible();
	await expect(page.getByText("Net total75.50 PLN")).toBeVisible();
});

test("a purchase sent again after a lost answer is still one", async ({ page }) => {
	const supplier = await addSupplier({ name: ownName("Hurt") });
	const lamp = await addGoods("Lampa");
	const { heading, quantity, total, create, alert, question } = form(page);
	const table = page.getByRole("table", { name: "Purchases" }).locator("tbody tr");
	await open(page, `/purchases/new?supplierId=${supplier.id}`);
	await choose(page, lamp);
	await expect(total).toContainText("80.00 PLN");
	await loseAnswer(page);
	await create.click();
	await expect(alert.first()).toBeVisible();
	await create.click();
	await expect(heading).toHaveText(/^PO-/);
	await page.goto(`/purchases?supplierId=${supplier.id}`);
	await expect(table).toHaveCount(1);

	// Changed before it was sent again, it could be a second purchase, so the person has to look.
	await page.goto(`/purchases/new?supplierId=${supplier.id}`);
	await choose(page, lamp);
	await expect(total).toContainText("80.00 PLN");
	await loseAnswer(page);
	await create.click();
	await expect(alert.first()).toBeVisible();
	await quantity(lamp.name).fill("2");
	await expect(total).toContainText("160.00 PLN");
	await create.click();
	await expect(alert).toContainText("already saved with other data");
	await alert.getByRole("link", { name: "Go to purchases" }).click();
	await question.getByRole("button", { name: "Discard" }).click();
	await expect(heading).toHaveText("Purchases");
	await page.goto(`/purchases?supplierId=${supplier.id}`);
	await expect(table).toHaveCount(2);
});

test("asks before typed data is lost", async ({ page }) => {
	const lamp = await addGoods("Lampa");
	const { heading, lines, question } = form(page);
	const list = page
		.getByRole("navigation", { name: "Main" })
		.getByRole("link", { name: "Purchases" });
	await open(page);
	await list.click();
	await expect(heading).toHaveText("Purchases");
	await page.goBack();
	await choose(page, lamp);
	await list.click();
	await expect(question).toContainText("Discard this purchase?");
	await question.getByRole("button", { name: "Keep editing" }).click();
	await expect(lines).toHaveCount(1);
	await list.click();
	await question.getByRole("button", { name: "Discard" }).click();
	await expect(heading).toHaveText("Purchases");
});

test("who changes a draft becomes its author", async ({ page }) => {
	const supplier = await addSupplier({ name: ownName("Hurt") });
	const other = await addSupplier({ name: ownName("Fabryka") });
	const lamp = await addGoods("Lampa");
	const chair = await addGoods("Krzesło");
	const unitCost = { amount: "70.00", currency: "PLN" } as const;
	const lines = [{ productId: lamp.id, quantity: 5, unitCost }];
	const { id, number } = await addPurchase({ supplier, lines });
	const { heading, option, quantity, price, save, question, remove, rows, ...fields } = form(page);
	const author = page.getByRole("region", { name: "Details" }).getByText("Ewa Nowak");
	const cancel = page.getByRole("link", { name: "Cancel" });
	await open(page, `/purchases/${id}`);
	await page.getByRole("link", { name: "Edit" }).click();
	await expect(heading).toHaveText(`Edit ${number}`);
	await expect(remove(supplier.name)).toBeVisible();
	await expect(quantity(lamp.name)).toHaveValue("5");
	await expect(price(lamp.name)).toHaveValue("70.00");

	// Nothing typed, so nothing to ask about, and saving it changes nothing.
	await cancel.click();
	await expect(heading).toHaveText(number);
	await page.getByRole("link", { name: "Edit" }).click();
	await save.click();
	await expect(heading).toHaveText(number);
	await expect(author).toHaveCount(0);

	await page.getByRole("link", { name: "Edit" }).click();
	await quantity(lamp.name).fill("9");
	await cancel.click();
	await question.getByRole("button", { name: "Keep editing" }).click();
	await fields.supplier.fill(other.name);
	await option.click();
	await choose(page, chair);
	await quantity(chair.name).fill("2");
	await remove(lamp.name).click();
	await save.click();

	await expect(heading).toHaveText(number);
	await expect(author).toBeVisible();
	await expect(page.getByRole("link", { name: other.name })).toBeVisible();
	await expect(rows).toHaveCount(1);
	await expect(rows).toContainText(chair.name);
	await expect(rows).toContainText("160.00 PLN");
});

test("a draft shows at once what is no longer active", async ({ page }) => {
	const supplier = await addSupplier({ name: ownName("Hurt") });
	const lamp = await addGoods("Lampa");
	const unitCost = { amount: "70.00", currency: "PLN" } as const;
	const lines = [{ productId: lamp.id, quantity: 5, unitCost }];
	const { id } = await addPurchase({ supplier, lines });
	await deactivateSupplier(supplier);
	await deactivateProduct(lamp);
	const fields = form(page);
	await open(page, `/purchases/${id}/edit`);

	await expect(fields.supplier).toHaveAccessibleDescription(/This supplier is inactive/);
	await expect(fields.lines).toContainText("This product is no longer sold. Remove it.");
	await fields.quantity(lamp.name).fill("6");
	await fields.save.click();
	await expect(fields.supplier).toBeFocused();
	await expect(fields.quantity(lamp.name)).toHaveValue("6");
});

test("somebody else changes and then submits the draft", async ({ page }) => {
	const supplier = await addSupplier({ name: ownName("Hurt") });
	const lamp = await addGoods("Lampa");
	const unitCost = { amount: "70.00", currency: "PLN" } as const;
	const content = (quantity: number) => ({
		supplierId: supplier.id,
		currency: "PLN" as const,
		lines: [{ productId: lamp.id, quantity, unitCost }],
	});
	const purchase = await addPurchase({ supplier, lines: content(1).lines });
	const { quantity, save, alert, heading } = form(page);
	const load = page.getByRole("button", { name: "Load current data" });
	await open(page, `/purchases/${purchase.id}/edit`);
	await quantity(lamp.name).fill("5");
	await changePurchase(purchase, content(7));
	await save.click();
	await expect(alert).toContainText("What you entered is still here.");
	await expect(quantity(lamp.name)).toHaveValue("5");
	await load.click();
	await expect(quantity(lamp.name)).toHaveValue("7");

	await quantity(lamp.name).fill("6");
	await movePurchase(purchase, "submit", 2);
	await save.click();
	await load.click();
	await expect(page.getByText("This purchase is no longer a draft")).toBeVisible();
	await page.getByRole("link", { name: "Go to the purchase" }).click();
	await expect(heading).toHaveText(purchase.number);
});

test("only a draft is edited", async ({ page }) => {
	const supplier = await addSupplier({ name: ownName("Hurt") });
	const { id } = await addPurchase({ supplier, status: "submitted" });
	await open(page, `/purchases/${id}`);
	await expect(page.getByRole("button", { name: "Approve" })).toBeVisible();
	await expect(page.getByRole("link", { name: "Edit" })).toHaveCount(0);
	await page.goto(`/purchases/${id}/edit`);
	await expect(page.getByText("no longer a draft")).toBeVisible();

	for (const missing of [randomUUID(), "not-an-identifier"]) {
		const answer = await page.goto(`/purchases/${missing}/edit`);
		expect(answer?.status(), missing).toBe(404);
	}
});

test("the warehouse can neither make nor edit a purchase", async ({ page }) => {
	const { id } = await addPurchase({ supplier: await addSupplier({ name: ownName("Hurt") }) });
	const { heading } = form(page);
	await open(page, "/purchases", "warehouse");
	await expect(heading).toHaveText("Purchases");
	await expect(page.getByRole("link", { name: "New purchase" })).toHaveCount(0);
	await page.goto(`/purchases/${id}`);
	await expect(heading).toHaveText(/^PO-/);
	await expect(page.getByRole("link", { name: "Edit" })).toHaveCount(0);
	for (const address of ["/purchases/new", `/purchases/${id}/edit`]) {
		await page.goto(address);
		await expect(heading, address).toHaveText(/no access/);
	}
});
