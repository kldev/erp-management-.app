import { randomUUID } from "node:crypto";
import { expect, test } from "@playwright/test";
import { check, onEachDevice } from "../support/accessibility";
import { addPerson } from "../support/accounts";
import { addCategory, addProduct } from "../support/catalog";
import { addCustomer } from "../support/customers";
import { addInvoice, addOrderInvoice } from "../support/invoices";
import { addOrder } from "../support/orders";
import { SignInScreen } from "../support/SignInScreen";

onEachDevice((width) => {
	const widths = width > 768 ? [width, 768, 1024, 1280] : [width];

	test("the sales are accessible", async ({ page }) => {
		const customer = await addCustomer({ name: `Hotel ${randomUUID()} ${"long-".repeat(25)}` });
		const unitPrice = { amount: "99999.99", currency: "PLN" } as const;
		const lines = [{ name: "Assembly", vatCategory: "zero", quantity: 1000, unitPrice } as const];
		await addInvoice({ customer, lines, status: "sent" });
		const category = await addCategory({ name: `Lamps ${randomUUID()}` });
		const name = `Lamp ${"long-".repeat(25)}`;
		const product = await addProduct({ name, category, stock: 1000, price: "9999.99" });
		await addOrderInvoice(
			await addOrder({ customer, lines: [{ productId: product.id, quantity: 900, discount: "" }] }),
			"sent",
		);
		await page.goto("/reports/sales");
		await new SignInScreen(page).signIn(await addPerson("finance"));
		await expect(page.getByText(customer.name).filter({ visible: true })).toBeVisible();
		for (const each of widths) {
			await page.setViewportSize({ width: each, height: 760 });
			await check(page, `sales at ${each}`);
		}

		await page.goto("/reports/sales?from=2026-05-02&to=2026-05-01");
		await expect(page.getByText("1 to 366 days")).toBeVisible();
		await check(page, "sales of a wrong period");
	});

	test("the stock value is accessible", async ({ page }) => {
		const name = `Lamps ${randomUUID()} ${"long-".repeat(10)}`;
		await addProduct({ name: "Lamp", category: await addCategory({ name }), stock: 100_000 });
		await page.goto("/reports/stock-value");
		await new SignInScreen(page).signIn(await addPerson("finance"));
		await expect(page.getByText(name).filter({ visible: true })).toBeVisible();
		for (const each of widths) {
			await page.setViewportSize({ width: each, height: 760 });
			await check(page, `stock value at ${each}`);
		}
	});

	test("the receivables are accessible", async ({ page }) => {
		const customer = await addCustomer({ name: `Hotel ${randomUUID()} ${"long-".repeat(25)}` });
		const unitPrice = { amount: "99999.99", currency: "PLN" } as const;
		const lines = [{ name: "Assembly", vatCategory: "zero", quantity: 1000, unitPrice } as const];
		await addInvoice({ customer, lines, status: "sent" });
		await page.goto("/reports/receivables");
		await new SignInScreen(page).signIn(await addPerson("finance"));
		await expect(page.getByText(customer.name).filter({ visible: true })).toBeVisible();
		for (const each of widths) {
			await page.setViewportSize({ width: each, height: 760 });
			await check(page, `receivables at ${each}`);
		}
	});
});
