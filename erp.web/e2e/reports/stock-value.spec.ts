import { randomUUID } from "node:crypto";
import { expect, test } from "@playwright/test";
import { addPerson } from "../support/accounts";
import { addCategory, addProduct, adjustStock } from "../support/catalog";
import { SignInScreen } from "../support/SignInScreen";

test("shows the value of each category at the current cost", async ({ page }) => {
	const category = await addCategory({ name: `Lamps ${randomUUID()}` });
	const lamp = await addProduct({ name: "Lamp", category, stock: 1200 });
	await addProduct({ name: "Old lamp", category, stock: 5, inactive: true });
	await addProduct({ name: "Sold out", category });
	const empty = await addCategory({ name: `Empty ${randomUUID()}` });
	await page.goto("/reports/stock-value");
	await new SignInScreen(page).signIn(await addPerson("finance"));

	const table = page.getByRole("table", { name: "Stock value" });
	const row = table.getByRole("row", { name: category.name });
	// Each piece costs 80.00.
	await expect(row.getByRole("cell")).toHaveText([category.name, "2", "1,205", "96,400.00 PLN"]);
	await expect(table.getByRole("row").last()).toContainText("Total");
	await expect(page.getByText(empty.name)).toHaveCount(0);
	await expect(page.getByText("at the current cost from the catalog")).toBeVisible();

	await adjustStock(lamp, -200, "Damaged");
	await page.reload();
	await expect(row.getByRole("cell")).toHaveText([category.name, "2", "1,005", "80,400.00 PLN"]);
});

test("the total is the sum of the categories", async ({ page }) => {
	const category = await addCategory({ name: `Chairs ${randomUUID()}` });
	await addProduct({ name: "Chair", category, stock: 3 });
	await page.goto("/reports/stock-value");
	await new SignInScreen(page).signIn(await addPerson("finance"));
	const values = page.getByRole("table", { name: "Stock value" }).locator("td:last-child");
	await expect(values.last()).toBeVisible();

	const amounts = (await values.allTextContents()).map((text) =>
		Math.round(Number(text.replace(/[^\d.]/g, "")) * 100),
	);
	const total = amounts.pop();
	expect(amounts.reduce((sum, amount) => sum + amount, 0)).toBe(total);
});
