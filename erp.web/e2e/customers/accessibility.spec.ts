import { randomUUID } from "node:crypto";
import { expect, test } from "@playwright/test";
import { check, onEachDevice } from "../support/accessibility";
import { addPerson } from "../support/accounts";
import { addCustomer, changeCustomer } from "../support/customers";
import { addInvoice, addOrderInvoice } from "../support/invoices";
import { addOrder } from "../support/orders";
import { SignInScreen } from "../support/SignInScreen";
import { ADMIN } from "../support/settings";

onEachDevice((width) => {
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

		await page.getByRole("button", { name: "Confirm without VIES" }).click();
		await page.getByRole("button", { name: "Confirm number" }).click();
		await expect(page.getByText("This field is required.")).toBeVisible();
		await check(page, "confirmation of a VAT number", true);
		await page.getByLabel("How it was checked").fill("long-".repeat(40));
		await page.getByRole("button", { name: "Confirm number" }).click();
		await expect(page.getByText("Valid today")).toBeVisible();
		await check(page, "customer with a confirmed number");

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
});
