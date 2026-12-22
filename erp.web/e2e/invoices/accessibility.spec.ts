import { randomUUID } from "node:crypto";
import { expect, test } from "@playwright/test";
import { check, onEachDevice } from "../support/accessibility";
import { addCustomer } from "../support/customers";
import { addInvoice, addOrderInvoice, moveInvoice, OVERDUE } from "../support/invoices";
import { addOrder } from "../support/orders";
import { SignInScreen } from "../support/SignInScreen";
import { ADMIN } from "../support/settings";
import {
	addDraftToBerlin,
	addSentToBerlin,
	confirmVatNumber,
	withoutVies,
} from "../support/vatNumbers";

onEachDevice((width) => {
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
		await page.getByRole("combobox", { name: "Currency" }).selectOption("EUR");
		await expect(page.getByRole("status").filter({ hasText: "EUR" })).toBeVisible();
		await check(page, "new invoice in EUR");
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

		// In EUR the summary has one more column.
		const inEuro = lines.map((line) => ({
			...line,
			unitPrice: { ...unitPrice, currency: "EUR" as const },
		}));
		const sent = await addInvoice({ customer, currency: "EUR", lines: inEuro, status: "sent" });
		await page.goto(`/invoices/${sent.id}`);
		await expect(page.getByText("NBP table")).toBeVisible();
		for (const middle of width > 768 ? [768, 1024, 1280, width] : [width]) {
			await page.setViewportSize({ width: middle, height: 760 });
			await check(page, `invoice in EUR at ${middle}`);
		}

		// An order gives a discount and a code to its lines.
		const order = await addOrder({ customer });
		const late = await addInvoice({ customer, dueDate: "2020-01-01" });
		for (const { id } of [await addOrderInvoice(order, "paid"), late]) {
			await page.goto(`/invoices/${id}`);
			await expect(page.getByRole("heading", { name: "VAT summary" })).toBeVisible();
			await check(page, `invoice ${id}`);
		}
	});

	test("a draft that waits for VIES is accessible", async ({ page }) => {
		const draft = await addDraftToBerlin();
		await confirmVatNumber(draft.customer);
		const bringBack = await withoutVies(page);
		await page.goto(`/invoices/${draft.id}`);
		await new SignInScreen(page).signIn(ADMIN);
		await expect(page.getByText("VIES is being asked")).toBeVisible();
		await check(page, "draft without an answer of VIES");
		await bringBack();
		const rate = page.getByText("0%, intra-EU supply").filter({ visible: true });
		await expect(rate).toBeVisible({ timeout: 10_000 });
		await check(page, "draft with 0% VAT");
	});

	test("the evidence of export is accessible", async ({ page }) => {
		const { id } = await addSentToBerlin();
		await page.goto(`/invoices/${id}`);
		await new SignInScreen(page).signIn(ADMIN);
		await expect(page.getByText("Evidence is missing.")).toBeVisible();
		await check(page, "invoice without evidence");
		await page.getByRole("button", { name: "Add evidence" }).click();
		const window = page.getByRole("dialog");
		const save = window.getByRole("button", { name: "Add evidence" });
		await save.click();
		await expect(page.getByText("This field is required.").first()).toBeVisible();
		await check(page, "wrong evidence", true);
		await window.getByLabel("Number").fill("long-".repeat(20));
		await window.getByRole("textbox", { name: "Date" }).fill("2026-01-02");
		await save.click();
		await expect(page.getByText("The evidence has been added.")).toBeVisible();
		await check(page, "invoice with evidence");
		await page.getByRole("button", { name: /^Remove/ }).click();
		await expect(page.getByRole("alertdialog")).toBeVisible();
		await check(page, "question before removing evidence", true);
	});
});
