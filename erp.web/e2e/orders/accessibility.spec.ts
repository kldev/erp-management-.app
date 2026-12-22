import { randomUUID } from "node:crypto";
import { expect, test } from "@playwright/test";
import { check, onEachDevice } from "../support/accessibility";
import { addCategory, addProduct } from "../support/catalog";
import { addCustomer } from "../support/customers";
import { addOrder, moveOrder } from "../support/orders";
import { SignInScreen } from "../support/SignInScreen";
import { ADMIN } from "../support/settings";

onEachDevice((width) => {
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
		await field.fill(name);
		await page.getByRole("option").first().click();
		await expect(page.getByRole("button", { name: /^Remove/ })).toBeVisible();
		await check(page, "chosen");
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
		await page.getByRole("radio", { name: "Another address in the EU" }).check();
		await page.getByRole("button", { name: "Create order" }).click();
		await expect(page.getByText("This field is required.")).toHaveCount(3);
		await check(page, "new order");
		for (const middle of width > 768 ? [768, 1024, 1280, width] : []) {
			await page.setViewportSize({ width: middle, height: 760 });
			await check(page, `new order at ${middle}`);
		}

		await page.getByRole("combobox", { name: "Currency" }).selectOption("EUR");
		await expect(page.getByText("NBP table")).toBeVisible();
		await check(page, "new order in EUR");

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
		const order = await addOrder({ customer, lines, currency: "EUR" });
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
});
