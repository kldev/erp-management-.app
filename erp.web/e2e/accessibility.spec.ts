import { randomUUID } from "node:crypto";
import { AxeBuilder } from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import { addAccount, addNewcomer, addPerson, rename } from "./accounts";
import { addCategory, addProduct, adjustStock, changeProduct, renameCategory } from "./catalog";
import { addCustomer, changeCustomer } from "./customers";
import { addInvoice, addOrderInvoice, moveInvoice, OVERDUE } from "./invoices";
import { addOrder, moveOrder } from "./orders";
import { openUserMenu, SignInScreen } from "./SignInScreen";
import { ADMIN } from "./settings";

/** Overlays are drawn outside the landmarks on purpose: focus moves into them by itself. */
async function check(page: Page, name: string, overlay: boolean | "choices" = false) {
	await test.step(name, async () => {
		const axe = new AxeBuilder({ page }).disableRules([
			...(overlay ? ["region"] : []),
			// Open choices hide the rest of the page from a screen reader, and leaving the field closes them.
			...(overlay === "choices" ? ["aria-hidden-focus", "page-has-heading-one"] : []),
		]);
		const { violations } = await axe.analyze();
		const found = violations.map(({ id, nodes }) => `${id}: ${nodes.map((node) => node.html)}`);
		expect.soft(found, name).toEqual([]);

		const overflow = await page.evaluate(
			() => document.documentElement.scrollWidth - document.documentElement.clientWidth,
		);
		expect.soft(overflow, `${name} does not scroll sideways`).toBeLessThanOrEqual(0);
	});
}

for (const [device, width] of [
	["a computer", 1440],
	["a phone", 360],
] as const) {
	test.describe(`on ${device}`, () => {
		test.use({ viewport: { width, height: 760 }, reducedMotion: "reduce" });

		test("pages before the application are accessible", async ({ page }) => {
			const ewa = await addNewcomer("finance");
			const screen = new SignInScreen(page);
			await page.goto("/sign-in?reason=expired");
			await expect(screen.submit).toBeVisible();
			await check(page, "sign-in");

			await screen.signIn({ ...ewa, password: "wrong" });
			await expect(page.getByRole("alert")).toBeVisible();
			await check(page, "refused sign-in");

			await screen.signIn(ewa);
			const change = page.getByRole("button", { name: "Change password" });
			await change.click();
			await expect(page.getByText("This field is required.")).toHaveCount(3);
			await check(page, "temporary password");
		});

		test("pages of the application are accessible", async ({ page }) => {
			await page.goto("/");
			await new SignInScreen(page).signIn(ADMIN);
			await expect(page.getByRole("heading", { level: 1 })).toHaveText("Administrator");
			await check(page, "home");

			for (const [address, heading] of [
				["/orders", "Orders"],
				["/accounts", "Accounts"],
				["/accounts?search=nobody-like-this", "Accounts"],
				["/change-password", "Change password"],
				["/nothing-here", "Page not found"],
			] as const) {
				await page.goto(address);
				await expect(page.getByRole("heading", { level: 1 })).toHaveText(heading);
				await check(page, address);
			}
		});

		test("the window of a new account is accessible", async ({ page }) => {
			await page.goto("/accounts");
			await new SignInScreen(page).signIn(ADMIN);
			await page.getByRole("button", { name: "New account" }).click();
			await page.getByRole("button", { name: "Create account" }).click();
			await expect(page.getByText("Choose at least one role.")).toBeVisible();
			await check(page, "new account", true);

			await page.getByRole("textbox", { name: "Name" }).fill("Ewa");
			await page.keyboard.press("Escape");
			await expect(page.getByRole("alertdialog")).toBeVisible();
			await check(page, "question", true);
		});

		test("the categories are accessible", async ({ page }) => {
			const category = await addCategory({ name: `Lamps ${randomUUID()} ${"long-".repeat(10)}` });
			await addCategory({ name: `Old ${randomUUID()}`, inactive: true });
			await page.goto("/categories");
			await new SignInScreen(page).signIn(ADMIN);
			const rename = page
				.getByRole("button", { name: `Rename ${category.name}` })
				.filter({ visible: true });
			await expect(rename).toBeVisible();
			await check(page, "categories");

			await rename.click();
			await renameCategory(category, `Lights ${randomUUID()}`);
			await page.getByRole("textbox", { name: "Name" }).fill("Lampy");
			await page.getByRole("button", { name: "Save name" }).click();
			await expect(page.getByRole("alert")).toContainText("in the meantime");
			await check(page, "outdated category", true);
		});

		test("the products are accessible", async ({ page }) => {
			const category = await addCategory({ name: `Lamps ${randomUUID()} ${"long-".repeat(10)}` });
			const product = await addProduct({
				name: `Lamp ${"long-".repeat(30)}`,
				sku: randomUUID() + "-X".repeat(2),
				category,
				price: "9999999.99",
				stock: 1_000_000,
			});
			await page.goto(`/products?search=${product.sku}&category=${category.id}`);
			await new SignInScreen(page).signIn(ADMIN);
			await expect(page.getByText(product.sku).filter({ visible: true })).toBeVisible();
			await check(page, "products");

			// Between a phone and a wide screen the table has fewer columns.
			for (const middle of width > 768 ? [768, 1024, 1280, 1440] : []) {
				await page.setViewportSize({ width: middle, height: 760 });
				await check(page, `products at ${middle}`);
			}
		});

		test("the customers are accessible", async ({ page }) => {
			const name = `Biuro ${randomUUID()} ${"long-".repeat(25)}`;
			const city = `Llanfair${"pwll".repeat(15)}`;
			await addCustomer({
				name,
				address: { street: "Main 1", postalCode: "1", city, country: "GS" },
			});
			await page.goto(`/customers?search=${name.slice(0, 40)}`);
			await new SignInScreen(page).signIn(ADMIN);
			await expect(page.getByText(name).filter({ visible: true })).toBeVisible();
			await check(page, "customers");

			for (const middle of width > 768 ? [768, 1024, 1280] : []) {
				await page.setViewportSize({ width: middle, height: 760 });
				await check(page, `customers at ${middle}`);
			}
		});

		test("the orders are accessible", async ({ page }) => {
			const name = `Biuro ${randomUUID()} ${"long-".repeat(25)}`;
			const customer = await addCustomer({ name });
			const category = await addCategory({ name: `Lamps ${randomUUID()}` });
			const product = await addProduct({ name: "Lamp", category, price: "99999.99", stock: 1000 });
			const lines = [{ productId: product.id, quantity: 1000, discount: "" }];
			await addOrder({ customer, lines });
			for (const status of ["shipped", "delivered", "cancelled"] as const) {
				await addOrder({ customer, status });
			}
			await page.goto(`/orders?customerId=${customer.id}`);
			await new SignInScreen(page).signIn(ADMIN);
			await expect(page.getByText("99,999,990.00").filter({ visible: true })).toBeVisible();
			await check(page, "orders");

			for (const middle of width > 768 ? [768, 1024, 1280] : []) {
				await page.setViewportSize({ width: middle, height: 760 });
				await check(page, `orders at ${middle}`);
			}
		});

		test("the invoices are accessible", async ({ page }) => {
			const name = `Biuro ${randomUUID()} ${"long-".repeat(25)}`;
			const customer = await addCustomer({ name });
			const unitPrice = { amount: "99999.99", currency: "PLN" } as const;
			const lines = [{ name: "Assembly", vatCategory: "zero", quantity: 1000, unitPrice } as const];
			await addInvoice({ customer, lines });
			for (const status of ["sent", "paid", "cancelled"] as const) {
				await addInvoice({ customer, status });
			}
			await page.goto(`/invoices?customerId=${customer.id}`);
			await new SignInScreen(page).signIn(ADMIN);
			await expect(page.getByText("99,999,990.00").filter({ visible: true })).toBeVisible();
			await check(page, "invoices");
			for (const middle of width > 768 ? [768, 1024, 1280] : []) {
				await page.setViewportSize({ width: middle, height: 760 });
				await check(page, `invoices at ${middle}`);
			}

			await page.goto("/invoices?status=overdue");
			await expect(page.getByText(OVERDUE.number).filter({ visible: true })).toBeVisible();
			await check(page, "overdue invoices");
		});

		test("the page of a new invoice is accessible", async ({ page }) => {
			const customer = await addCustomer({ name: `Biuro ${"long-".repeat(30)}` });
			await page.goto(`/invoices/new?customerId=${customer.id}`);
			await new SignInScreen(page).signIn(ADMIN);
			await page.getByRole("textbox", { name: "Name of line 1" }).fill("long-".repeat(40));
			await page.getByRole("textbox", { name: /^Quantity/ }).fill("1000000");
			await page.getByRole("textbox", { name: /^Net unit price/ }).fill("9999999.99");
			await expect(page.getByText("9,999,999,990,000.00").first()).toBeVisible();
			await check(page, "new invoice");
			for (const middle of width > 768 ? [768, 1024, 1280, width] : []) {
				await page.setViewportSize({ width: middle, height: 760 });
				await check(page, `new invoice at ${middle}`);
			}
			await page.getByRole("button", { name: "Add line" }).click();
			await page.getByRole("textbox", { name: "Due date" }).fill("");
			await page.getByRole("button", { name: "Create draft" }).click();
			await expect(page.getByText("This field is required.")).toHaveCount(3);
			await check(page, "wrong invoice");
		});

		test("the invoice page is accessible", async ({ page }) => {
			const customer = await addCustomer({ name: `Biuro ${"long-".repeat(30)}` });
			const unitPrice = { amount: "99999.99", currency: "PLN" } as const;
			const lines = (["standard", "reduced", "super_reduced", "zero"] as const).map(
				(vatCategory) => ({
					name: `Assembly ${"long-".repeat(30)}`,
					vatCategory,
					quantity: 1000,
					unitPrice,
				}),
			);
			const invoice = await addInvoice({ customer, lines });
			await page.goto(`/invoices/${invoice.id}`);
			await new SignInScreen(page).signIn(ADMIN);
			const send = page.getByRole("button", { name: "Send invoice" });
			await expect(send).toBeVisible();
			await check(page, "draft");
			for (const middle of width > 768 ? [768, 1024, 1280, width] : []) {
				await page.setViewportSize({ width: middle, height: 760 });
				await check(page, `draft at ${middle}`);
			}
			await page.getByRole("button", { name: "Change due date" }).click();
			await page.getByRole("textbox", { name: "Due date" }).fill("");
			await page.getByRole("button", { name: "Save" }).click();
			await expect(page.getByText("This field is required.")).toBeVisible();
			await check(page, "change of the due date", true);
			await page.getByRole("button", { name: "Open calendar" }).click();
			await expect(page.getByRole("grid")).toBeVisible();
			await check(page, "calendar", true);
			await page.keyboard.press("Escape");
			await expect(page.getByRole("grid")).toHaveCount(0);
			await page.getByRole("textbox", { name: "Due date" }).fill("2099-01-16");
			await page.getByRole("button", { name: "Save" }).click();
			await expect(page.getByText("The due date has been changed.")).toBeVisible();
			const question = page.getByRole("alertdialog");
			await send.click();
			await expect(question).toBeVisible();
			await check(page, "question before sending", true);
			await question.getByRole("button", { name: "Send invoice" }).click();
			await expect(page.getByText("Sent as INV-")).toBeVisible();
			await check(page, "sent invoice");

			await moveInvoice(invoice, "cancel", 3);
			await page.getByRole("button", { name: "Mark as paid" }).click();
			await question.getByRole("button", { name: "Mark as paid" }).click();
			await expect(page.getByRole("alert")).toContainText("in the meantime");
			await check(page, "outdated invoice");

			// An order gives a discount and a code to its lines.
			const order = await addOrder({ customer });
			const late = await addInvoice({ customer, dueDate: "2020-01-01" });
			for (const { id } of [await addOrderInvoice(order, "paid"), late]) {
				await page.goto(`/invoices/${id}`);
				await expect(page.getByRole("heading", { name: "VAT summary" })).toBeVisible();
				await check(page, `invoice ${id}`);
			}
		});

		test("a choice with a search is accessible", async ({ page }) => {
			const name = `Biuro ${randomUUID()} ${"long-".repeat(25)}`;
			await addCustomer({ name });
			await addCustomer({ name: `${name}2` });
			await page.goto("/orders/new");
			await new SignInScreen(page).signIn(ADMIN);
			const field = page.getByRole("combobox", { name: "Customer" });
			await field.fill(name.slice(0, 40));
			await expect(page.getByRole("option")).toHaveCount(2);
			await check(page, "choices", "choices");
			await field.fill(randomUUID());
			await expect(page.getByText("Nothing found.")).toBeVisible();
			await check(page, "no choices", "choices");
		});

		test("the page of a new order is accessible", async ({ page }) => {
			const customer = await addCustomer({
				name: `Biuro ${randomUUID()} ${"long-".repeat(25)}`,
				address: { street: "Main 1", postalCode: "1", city: "Berlin", country: "DE" },
			});
			const category = await addCategory({ name: `Lamps ${randomUUID()}` });
			const product = await addProduct({
				name: `Lamp ${"long-".repeat(30)}`,
				sku: randomUUID() + "-X".repeat(2),
				category,
				price: "99999.99",
				stock: 1000,
			});
			await page.goto(`/orders/new?customerId=${customer.id}`);
			await new SignInScreen(page).signIn(ADMIN);
			await page.getByRole("combobox", { name: "Add product" }).fill(product.sku);
			await page.getByRole("option").click();
			await page.getByRole("textbox", { name: /^Quantity/ }).fill("1000000");
			await expect(page.getByText("99,999,990,000.00").first()).toBeVisible();
			await expect(page.getByText("Only 1,000 in stock.")).toBeVisible();
			await page.getByRole("radio", { name: "Another address in Poland" }).check();
			await page.getByRole("button", { name: "Create order" }).click();
			await expect(page.getByText("This field is required.")).toHaveCount(3);
			await check(page, "new order");
			for (const middle of width > 768 ? [768, 1024, 1280, width] : []) {
				await page.setViewportSize({ width: middle, height: 760 });
				await check(page, `new order at ${middle}`);
			}

			await page.getByRole("textbox", { name: /^Discount/ }).fill("x");
			await expect(page.getByText("A discount is from 0")).toBeVisible();
			await check(page, "wrong line");
			await page.getByRole("link", { name: "Orders" }).first().click();
			await expect(page.getByRole("alertdialog")).toBeVisible();
			await check(page, "question before leaving", true);
		});

		test("the order page is accessible", async ({ page }) => {
			const customer = await addCustomer({ name: `Biuro ${"long-".repeat(30)}` });
			const category = await addCategory({ name: `Lamps ${randomUUID()}` });
			const product = await addProduct({
				name: `Lamp ${"long-".repeat(30)}`,
				sku: randomUUID() + "-X".repeat(2),
				category,
				price: "99999.99",
				stock: 1000,
			});
			const lines = [{ productId: product.id, quantity: 1000, discount: "12.55" }];
			const order = await addOrder({ customer, lines });
			await page.goto(`/orders/${order.id}`);
			await new SignInScreen(page).signIn(ADMIN);
			const ship = page.getByRole("button", { name: "Mark as shipped" });
			await expect(ship).toBeVisible();
			await check(page, "order");
			for (const middle of width > 768 ? [768, 1024, 1280, width] : []) {
				await page.setViewportSize({ width: middle, height: 760 });
				await check(page, `order at ${middle}`);
			}

			await page.getByRole("button", { name: "Cancel order" }).click();
			await expect(page.getByRole("alertdialog")).toBeVisible();
			await check(page, "question before cancelling", true);
			await page.getByRole("button", { name: "Keep order" }).click();

			await moveOrder(order, "cancel");
			await ship.click();
			await page.getByRole("alertdialog").getByRole("button", { name: "Mark as shipped" }).click();
			await expect(page.getByRole("alert")).toContainText("in the meantime");
			await check(page, "outdated order");
		});

		test("the window of a new customer is accessible", async ({ page }) => {
			await page.goto("/customers");
			await new SignInScreen(page).signIn(ADMIN);
			await page.getByRole("button", { name: "New customer" }).click();
			await page.getByRole("button", { name: "Create customer" }).click();
			await expect(page.getByText("This field is required.")).toHaveCount(4);
			await check(page, "new customer", true);
		});

		test("the customer page is accessible", async ({ page }) => {
			const customer = await addCustomer({
				name: `Biuro ${"long-".repeat(30)}`,
				email: `${"a".repeat(200)}@example.com`,
			});
			await addOrderInvoice(await addOrder({ customer }), "paid");
			await addOrder({ customer, status: "cancelled" });
			const unitPrice = { amount: "99999.99", currency: "PLN" } as const;
			const lines = [{ name: "Assembly", vatCategory: "zero", quantity: 1000, unitPrice } as const];
			await addInvoice({ customer, lines });
			await page.goto(`/customers/${customer.id}`);
			await new SignInScreen(page).signIn(ADMIN);
			const deactivate = page.getByRole("button", { name: "Deactivate customer" });
			await expect(deactivate).toBeVisible();
			await check(page, "customer");
			for (const middle of width > 768 ? [768, 1024, 1280, width] : []) {
				await page.setViewportSize({ width: middle, height: 760 });
				await check(page, `customer at ${middle}`);
			}

			await changeCustomer(customer, { name: "Another name" });
			await deactivate.click();
			await expect(page.getByRole("alert")).toContainText("in the meantime");
			await check(page, "outdated customer");
		});

		test("the windows of changes are accessible", async ({ page }) => {
			const customer = await addCustomer({ name: "Biuro" });
			await page.goto(`/customers/${customer.id}`);
			await new SignInScreen(page).signIn(ADMIN);
			const save = page.getByRole("button", { name: "Save", exact: true });
			await page.getByRole("button", { name: "Change details" }).click();
			await page.getByRole("textbox", { name: "Tax number" }).fill("");
			await save.click();
			await expect(page.getByText("A company needs a tax number.")).toBeVisible();
			await check(page, "wrong details", true);
			await page.keyboard.press("Escape");
			await page.getByRole("button", { name: "Discard" }).click();

			await page.getByRole("button", { name: "Change address" }).click();
			await page.getByRole("textbox", { name: "City" }).fill("");
			await save.click();
			await expect(page.getByText("This field is required.")).toBeVisible();
			await check(page, "wrong address", true);
			await page.keyboard.press("Escape");
			await page.getByRole("button", { name: "Discard" }).click();

			await page.getByRole("button", { name: "Change phone" }).click();
			await check(page, "change of the phone", true);
			await page.keyboard.press("Escape");

			await page.getByRole("button", { name: "Change e-mail" }).click();
			await page.getByRole("textbox").fill("biuro");
			await save.click();
			await expect(page.getByText(/wrong format/)).toBeVisible();
			await check(page, "wrong e-mail", true);
			await changeCustomer(customer, { phone: "12 345" });
			await page.getByRole("textbox").fill("biuro@example.com");
			await save.click();
			await expect(page.getByRole("alert")).toContainText("in the meantime");
			await check(page, "outdated e-mail", true);
		});

		test("the customer page without changes is accessible", async ({ page }) => {
			const customer = await addCustomer({
				name: `Biuro ${"long-".repeat(30)}`,
				email: `${"a".repeat(200)}@example.com`,
			});
			await page.goto(`/customers/${customer.id}`);
			await new SignInScreen(page).signIn(await addPerson("finance"));
			await expect(page.getByText("Kraków")).toBeVisible();
			await check(page, "customer to read");
		});

		test("the window of a new product is accessible", async ({ page }) => {
			await page.goto("/products");
			await new SignInScreen(page).signIn(ADMIN);
			await page.getByRole("button", { name: "New product" }).click();
			await page.getByRole("button", { name: "Create product" }).click();
			await expect(page.getByText("This field is required.")).toHaveCount(5);
			await check(page, "new product", true);
		});

		test("the product page is accessible", async ({ page }) => {
			const category = await addCategory({ name: `Lamps ${randomUUID()} ${"long-".repeat(10)}` });
			const product = await addProduct({ name: `Lamp ${"long-".repeat(30)}`, category });
			await adjustStock(product, 1_000_000, "a".repeat(200));
			await adjustStock(product, -999_990, "Broken in transport");
			await addOrder({
				customer: await addCustomer({ name: "Biuro" }),
				lines: [{ productId: product.id, quantity: 1, discount: "" }],
			});
			await category.deactivate();
			await page.goto(`/products/${product.id}`);
			await new SignInScreen(page).signIn(ADMIN);
			const price = page.getByRole("textbox", { name: "Price" });
			await expect(price).toBeVisible();
			await expect(page.getByText("Broken in transport").filter({ visible: true })).toBeVisible();
			await check(page, "product");

			await changeProduct(product, { name: "Another lamp" });
			await price.fill("1");
			await page.getByRole("button", { name: "Save details" }).click();
			await expect(page.getByRole("alert")).toContainText("in the meantime");
			await check(page, "outdated product");
		});

		test("the window of an adjustment is accessible", async ({ page }) => {
			const category = await addCategory({ name: `Lamps ${randomUUID()}` });
			const product = await addProduct({ name: "Lamp", category });
			await page.goto(`/products/${product.id}`);
			await new SignInScreen(page).signIn(ADMIN);
			await page.getByRole("button", { name: "Adjust stock" }).click();
			const dialog = page.getByRole("dialog");
			await dialog.getByRole("button", { name: "Adjust stock" }).click();
			await expect(dialog.getByText("Write why the stock is different.")).toBeVisible();
			await check(page, "adjustment", true);
		});

		test("the product page without changes is accessible", async ({ page }) => {
			const category = await addCategory({ name: `Lamps ${randomUUID()}` });
			const product = await addProduct({ name: `Lamp ${"long-".repeat(30)}`, category });
			await page.goto(`/products/${product.id}`);
			await new SignInScreen(page).signIn(await addPerson("sales"));
			await expect(page.getByText(product.sku)).toBeVisible();
			await check(page, "product to read");
		});

		test("the own account page is accessible", async ({ page }) => {
			const adam = await addPerson("administrator");
			await page.goto(`/accounts?search=${adam.email}`);
			await new SignInScreen(page).signIn(adam);
			// Narrow screens show the list twice, as a table and as cards.
			await page.getByRole("link", { name: adam.name }).filter({ visible: true }).click();
			await expect(page.getByRole("note")).toBeVisible();
			await check(page, "own account");
		});

		test("the account page is accessible", async ({ page }) => {
			const account = await addAccount({ name: `Ewa ${"Nowak-".repeat(20)}`, roles: ["hr"] });
			await page.goto(`/accounts/${account.id}`);
			await new SignInScreen(page).signIn(ADMIN);
			await expect(page.getByRole("heading", { level: 1 })).toHaveText(account.name);
			await check(page, "account");
			await page.getByRole("button", { name: "Block account" }).click();
			await expect(page.getByRole("alertdialog")).toBeVisible();
			await check(page, "question before blocking");
			await page.getByRole("button", { name: "Keep active" }).click();
			await page.getByRole("button", { name: "Set temporary password" }).click();
			await page.getByRole("button", { name: "Set password" }).click();
			await expect(page.getByText("This field is required.")).toBeVisible();
			await check(page, "temporary password");
			await page.getByRole("button", { name: "Cancel" }).click();

			await rename(account, "Ewa Kowalska");
			await page.getByRole("textbox", { name: "Name" }).fill("Ewa");
			await page.getByRole("button", { name: "Save details" }).click();
			await expect(page.getByRole("alert")).toContainText("in the meantime");
			await check(page, "outdated account");
		});

		test("no access and the open menus are accessible", async ({ page }) => {
			await page.goto("/accounts");
			await new SignInScreen(page).signIn(await addPerson("warehouse", "purchasing"));
			await expect(page.getByRole("heading", { level: 1 })).toHaveText(/no access/);
			await check(page, "no access");

			if (width < 768) {
				await page.getByRole("button", { name: "Open menu" }).click();
				await expect(page.getByRole("dialog", { name: "Menu" })).toBeVisible();
				await check(page, "menu", true);
			} else {
				await page.getByRole("button", { name: "Hide menu names" }).click();
				await page.getByRole("link", { name: "Products" }).hover();
				await expect(page.getByText("Products").last()).toBeVisible();
				await check(page, "folded menu", true);
			}
			await openUserMenu(page);
			await expect(page.getByRole("menuitem", { name: "Sign out" })).toBeVisible();
			await check(page, "user menu", true);
		});
	});
}
