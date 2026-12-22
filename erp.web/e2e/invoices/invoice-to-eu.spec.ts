import { expect, type Page, test } from "@playwright/test";
import { addPerson } from "../support/accounts";
import { addInvoice } from "../support/invoices";
import { refuse } from "../support/refusals";
import { SignInScreen } from "../support/SignInScreen";
import {
	addDraftToBerlin,
	confirmVatNumber,
	invalidNumber,
	withoutVies,
} from "../support/vatNumbers";

const card = (page: Page) => ({
	status: page.getByRole("region", { name: "Status" }).getByRole("status").last(),
	send: page.getByRole("button", { name: "Send invoice" }),
	question: page.getByRole("alertdialog"),
	alert: page.getByRole("alert"),
	waiting: page.getByText("VIES is being asked about the EU VAT number"),
	expected: page.getByText("The invoice will be sent with these sums."),
	vat: page.getByRole("table", { name: "VAT summary" }).locator("tbody tr").first(),
	value: (name: string) =>
		page
			.locator("dl > div")
			.filter({ has: page.getByRole("term").filter({ hasText: name }) })
			.getByRole("definition"),
});

async function open(page: Page, { id }: { id: string }) {
	await page.goto(`/invoices/${id}`);
	await new SignInScreen(page).signIn(await addPerson("finance"));
}

test("waits for VIES by itself and then asks about the sum without VAT", async ({ page }) => {
	const draft = await addDraftToBerlin();
	await confirmVatNumber(draft.customer);
	const { status, send, question, waiting, expected, vat, value } = card(page);
	const bringBack = await withoutVies(page);
	await open(page, draft);
	await expect(value("EU VAT number")).toHaveText("Not checked today");
	await expect(value("Goods go to")).toHaveText("Germany");
	await expect(waiting).toBeVisible();
	await expect(send).toBeDisabled();
	await expect(expected).toHaveCount(0);
	await expect(vat).toContainText("159.89 PLN");

	await bringBack();
	await expect(value("EU VAT number")).toContainText("Valid today", { timeout: 10_000 });
	await expect(waiting).toHaveCount(0);
	await expect(expected).toBeVisible();
	await expect(vat.getByRole("cell")).toHaveText([
		"0%, intra-EU supply",
		"129.99 PLN",
		"0.00 PLN",
		"129.99 PLN",
	]);
	await send.click();
	await expect(question).toContainText("Bürobedarf Nord, 129.99 PLN");
	await question.getByRole("button", { name: "Send invoice" }).click();
	await expect(status).toHaveText("Sent");
	await expect(page.getByText(/^Sent as INV-/)).toBeVisible();
	await expect(vat).toContainText("0%, intra-EU supply");
	await expect(expected).toHaveCount(0);
	await expect(value("EU VAT number")).toContainText(/^Valid(?! today)/);
	await expect(value("EU VAT number")).toContainText("Certificate");
	await expect(value("Goods go to")).toHaveText("Germany");
});

test("a number that is not valid gives Polish VAT", async ({ page }) => {
	const draft = await addDraftToBerlin({ taxNumber: invalidNumber() });
	const { status, send, question, vat, value } = card(page);
	await open(page, draft);
	// The real way: the API asks, and the page shows the answer without a reload.
	await expect(value("EU VAT number")).toContainText("Not valid", { timeout: 15_000 });
	await expect(value("EU VAT number")).toContainText("Checked in VIES");
	await send.click();
	await expect(question).toContainText("159.89 PLN");
	await question.getByRole("button", { name: "Send invoice" }).click();
	await expect(status).toHaveText("Sent");
	await expect(vat).toContainText("23%");
	await expect(vat).not.toContainText("intra-EU");
});

test("a result from yesterday is not enough, and the page starts to wait", async ({ page }) => {
	const draft = await addDraftToBerlin();
	await confirmVatNumber(draft.customer);
	const { send, question, waiting, alert, status } = card(page);
	await open(page, draft);
	await expect(send).toBeEnabled({ timeout: 10_000 });
	const bringBack = await withoutVies(page);
	await refuse(page, { id: draft.id, text: '"send"', code: "invoice.vat_number_not_checked" });
	await send.click();
	await question.getByRole("button", { name: "Send invoice" }).click();
	await expect(waiting).toBeVisible();
	await expect(alert).toHaveCount(0);
	await expect(send).toBeDisabled();

	await bringBack();
	await expect(send).toBeEnabled({ timeout: 10_000 });
	await expect(alert).toHaveCount(0);
	await send.click();
	await question.getByRole("button", { name: "Send invoice" }).click();
	await expect(status).toHaveText("Sent");
});

test("an invoice in Poland says nothing about VIES", async ({ page }) => {
	const { customer } = await addDraftToBerlin();
	await open(page, await addInvoice({ customer }));
	const { send, value } = card(page);
	await expect(send).toBeEnabled();
	await expect(value("EU VAT number")).toHaveCount(0);
	await expect(value("Goods go to")).toHaveCount(0);
});
