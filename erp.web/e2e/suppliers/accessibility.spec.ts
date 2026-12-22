import { randomUUID } from "node:crypto";
import { expect, test } from "@playwright/test";
import { check, onEachDevice } from "../support/accessibility";
import { addCategory, addProduct } from "../support/catalog";
import { addPurchase } from "../support/purchases";
import { SignInScreen } from "../support/SignInScreen";
import { ADMIN } from "../support/settings";
import { addSupplier, changeSupplierPhone } from "../support/suppliers";

onEachDevice((width) => {
	test("the suppliers are accessible", async ({ page }) => {
		const name = `Biuro ${randomUUID()} ${"long-".repeat(25)}`;
		const city = `Llanfair${"pwll".repeat(15)}`;
		await addSupplier({
			name,
			address: { street: "Main 1", postalCode: "1", city, country: "GS" },
		});
		await page.goto(`/suppliers?search=${name.slice(0, 40)}`);
		await new SignInScreen(page).signIn(ADMIN);
		await expect(page.getByText(name).filter({ visible: true })).toBeVisible();
		await check(page, "suppliers");

		for (const middle of width > 768 ? [768, 1024, 1280] : []) {
			await page.setViewportSize({ width: middle, height: 760 });
			await check(page, `suppliers at ${middle}`);
		}
	});

	test("the window of a new supplier is accessible", async ({ page }) => {
		await page.goto("/suppliers");
		await new SignInScreen(page).signIn(ADMIN);
		await page.getByRole("button", { name: "New supplier" }).click();
		await page.getByRole("button", { name: "Create supplier" }).click();
		await expect(page.getByText("This field is required.")).toHaveCount(5);
		await check(page, "new supplier", true);
	});

	test("the supplier page is accessible", async ({ page }) => {
		const supplier = await addSupplier({
			name: `Biuro ${"long-".repeat(30)}`,
			email: `${"a".repeat(200)}@example.com`,
		});
		const category = await addCategory({ name: `Lamps ${randomUUID()}` });
		const product = await addProduct({ name: "Lamp", category });
		const unitCost = { amount: "99999.99", currency: "PLN" } as const;
		await addPurchase({ supplier, lines: [{ productId: product.id, quantity: 1000, unitCost }] });
		await addPurchase({ supplier, status: "cancelled" });
		await page.goto(`/suppliers/${supplier.id}`);
		await new SignInScreen(page).signIn(ADMIN);
		const deactivate = page.getByRole("button", { name: "Deactivate supplier" });
		await expect(deactivate).toBeVisible();
		await check(page, "supplier");
		for (const middle of width > 768 ? [768, 1024, 1280, width] : []) {
			await page.setViewportSize({ width: middle, height: 760 });
			await check(page, `supplier at ${middle}`);
		}

		await changeSupplierPhone(supplier, "99 999");
		await deactivate.click();
		await expect(page.getByRole("alert")).toContainText("in the meantime");
		await check(page, "outdated supplier");
	});

	test("the windows of changes are accessible", async ({ page }) => {
		const supplier = await addSupplier({ name: "Biuro" });
		await page.goto(`/suppliers/${supplier.id}`);
		await new SignInScreen(page).signIn(ADMIN);
		const save = page.getByRole("button", { name: "Save", exact: true });
		await page.getByRole("button", { name: "Change details" }).click();
		await page.getByRole("textbox", { name: "Tax number" }).fill("");
		await save.click();
		await expect(page.getByText("This field is required.")).toBeVisible();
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
		await changeSupplierPhone(supplier, "12 345");
		await page.getByRole("textbox").fill("biuro@example.com");
		await save.click();
		await expect(page.getByRole("alert")).toContainText("in the meantime");
		await check(page, "outdated e-mail", true);
	});
});
