import { randomUUID } from "node:crypto";
import { expect, test } from "@playwright/test";
import { addPerson } from "../support/accounts";
import { addCustomer } from "../support/customers";
import { addInvoice, moveInvoice, OVERDUE } from "../support/invoices";
import { SignInScreen } from "../support/SignInScreen";

test("shows who has to pay, and the customer leads to the card", async ({ page }) => {
	const customer = await addCustomer({ name: `Hotel ${randomUUID()}` });
	const paid = await addInvoice({ customer, status: "sent" });
	await addInvoice({ customer, status: "sent" });
	await addInvoice({ customer });
	await page.goto("/reports/receivables");
	await new SignInScreen(page).signIn(await addPerson("finance"));

	const table = page.getByRole("table", { name: "Customers" });
	const cells = table.getByRole("row", { name: customer.name }).getByRole("cell");
	// Two times 100.00 net. The draft does not count.
	await expect(cells).toHaveText([customer.name, "246.00", "–", "–", "–", "–", "246.00"]);
	const late = table.getByRole("row", { name: OVERDUE.buyerName }).getByRole("cell");
	await expect(late.nth(1)).toHaveText("–");
	await expect(late.nth(5)).not.toHaveText("–");
	// The one who is late comes before the others.
	await expect(table.getByRole("row").nth(1)).toContainText(OVERDUE.buyerName);

	await moveInvoice(paid, "pay", 2);
	await page.reload();
	await expect(cells).toHaveText([customer.name, "123.00", "–", "–", "–", "–", "123.00"]);

	await table.getByRole("link", { name: customer.name }).click();
	await expect(page.getByRole("heading", { level: 1 })).toHaveText(customer.name);
});

test.describe("on a phone", () => {
	test.use({ viewport: { width: 360, height: 740 } });

	test("a customer has only the periods with something to pay", async ({ page }) => {
		const customer = await addCustomer({ name: `Hotel ${randomUUID()}` });
		await addInvoice({ customer, status: "sent" });
		await page.goto("/reports/receivables");
		await new SignInScreen(page).signIn(await addPerson("finance"));

		const item = page.getByRole("listitem").filter({ hasText: customer.name });
		await expect(item).toContainText("Not overdue");
		await expect(item).toContainText("123.00 PLN");
		await expect(item).not.toContainText("days");
	});
});
