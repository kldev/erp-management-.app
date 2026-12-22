import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import type { Role } from "../../src/api/generated/models";
import { addPerson } from "../support/accounts";
import { addInvoice, dayFromToday, dayText, moveInvoice } from "../support/invoices";
import { tabTo } from "../support/keyboard";
import { SignInScreen } from "../support/SignInScreen";
import { addSentToBerlin } from "../support/vatNumbers";

const card = (page: Page) => {
	const window = page.getByRole("dialog", { name: "Add evidence" });
	const section = page.getByRole("region", { name: "Export evidence" });
	return {
		section,
		missing: section.getByText("Evidence is missing."),
		documents: section.getByRole("listitem"),
		add: section.getByRole("button", { name: "Add evidence" }),
		remove: (number: string) => section.getByRole("button", { name: `Remove ${number}` }),
		question: page.getByRole("alertdialog"),
		window,
		kind: window.getByLabel("Document"),
		number: window.getByRole("textbox", { name: "Number" }),
		date: window.getByRole("textbox", { name: "Date" }),
		save: window.getByRole("button", { name: "Add evidence" }),
	};
};

async function open(page: Page, address: string, role: Role = "finance") {
	const person = await addPerson(role);
	await page.goto(address);
	await new SignInScreen(page).signIn(person);
	await expect(page.getByRole("navigation", { name: "Main" })).toBeVisible();
	return person;
}

test("evidence takes the invoice off the list of those without it", async ({ page }) => {
	const name = `Bürobedarf ${randomUUID()}`;
	const { id } = await addSentToBerlin({ name });
	const rows = page.getByRole("table", { name: "Invoices" }).locator("tbody tr");
	const { missing, documents, add, remove, question, window, kind, number, date, save } =
		card(page);
	const person = await open(page, `/invoices?search=${name}`);
	const tab = page.getByRole("navigation", { name: "Invoices by status" });
	await tab.getByRole("link", { name: "No evidence" }).click();
	await expect(page).toHaveURL(/status=no_evidence/);
	await expect(rows).toHaveCount(1);
	await rows.getByRole("link").first().click();
	await expect(missing).toBeVisible();

	await add.click();
	await expect(number).toBeFocused();
	await save.click();
	await expect(window.getByText("This field is required.")).not.toHaveCount(0);
	await number.fill("CMR 123/2026");
	await date.fill(dayFromToday(1));
	await save.click();
	await expect(window.getByText("cannot be later than today")).toBeVisible();
	await expect(date).toBeFocused();
	await kind.selectOption("Confirmation of the carrier");
	await date.fill(dayFromToday(-1));
	await save.click();
	await expect(window).toHaveCount(0);
	await expect(add).toBeFocused();
	await expect(page.getByText("The evidence has been added.")).toBeVisible();
	await expect(missing).toHaveCount(0);
	await expect(documents).toHaveCount(1);
	await expect(documents).toContainText("CMR 123/2026");
	await expect(documents).toContainText(
		`Confirmation of the carrier, ${dayText(dayFromToday(-1))}`,
	);
	await expect(documents).toContainText(`by ${person.name}`);

	await page.goto(`/invoices?search=${name}&status=no_evidence`);
	await expect(page.getByText("No invoices match these filters.")).toBeVisible();

	// A mistake is removed, and then the invoice is back on the list.
	await page.goto(`/invoices/${id}`);
	await remove("CMR 123/2026").click();
	await expect(question).toContainText("Confirmation of the carrier CMR 123/2026.");
	await question.getByRole("button", { name: "Keep evidence" }).click();
	await expect(documents).toHaveCount(1);
	await remove("CMR 123/2026").click();
	await question.getByRole("button", { name: "Remove evidence" }).click();
	await expect(page.getByText("The evidence has been removed.")).toBeVisible();
	await expect(missing).toBeVisible();
	await expect(documents).toHaveCount(0);
	await page.goto(`/invoices?search=${name}&status=no_evidence`);
	await expect(rows).toHaveCount(1);
});

test("evidence is added and removed without a mouse, also to a paid invoice", async ({ page }) => {
	const { id } = await addSentToBerlin();
	await moveInvoice({ id }, "pay", 2);
	const { keyboard } = page;
	const { section, missing, documents, add, remove, question, number } = card(page);
	await open(page, `/invoices/${id}`);
	await tabTo(page, add);
	await keyboard.press("Enter");
	await expect(number).toBeFocused();
	await keyboard.type("CMR 7");
	await keyboard.press("Tab");
	await keyboard.type("2/1/2026");
	await keyboard.press("Enter");
	await expect(documents).toContainText("CMR consignment note, 2 Jan 2026");
	await expect(add).toBeFocused();

	await tabTo(page, remove("CMR 7"));
	await keyboard.press("Enter");
	await expect(question.getByRole("button").first()).toBeFocused();
	await keyboard.press("Tab");
	await keyboard.press("Enter");
	await expect(missing).toBeVisible();
	await expect(section.locator(":focus")).toContainText("The evidence has been removed.");
});

test("somebody cancels the invoice while evidence is being added", async ({ page }) => {
	const { id } = await addSentToBerlin();
	const { section, add, window, number, date, save } = card(page);
	const load = window.getByRole("button", { name: "Load current data" });
	await open(page, `/invoices/${id}`);
	await add.click();
	await number.fill("CMR 8");
	await date.fill("2026-01-02");
	await moveInvoice({ id }, "cancel", 2);
	await save.click();
	await expect(window.getByRole("alert")).toContainText("in the meantime");
	await load.click();
	await expect(window).toHaveCount(0);
	await expect(section).toHaveCount(0);
	await expect(page.locator("h1").locator("..")).toContainText("Cancelled");
});

test("what was typed stays when somebody pays the invoice", async ({ page }) => {
	const { id } = await addSentToBerlin();
	const { add, documents, window, number, date, save } = card(page);
	await open(page, `/invoices/${id}`);
	await add.click();
	await number.fill("CMR 9");
	await date.fill("2026-01-02");
	await moveInvoice({ id }, "pay", 2);
	await save.click();
	await window.getByRole("button", { name: "Load current data" }).click();
	await expect(number).toBeFocused();
	await expect(number).toHaveValue("CMR 9");
	await save.click();
	await expect(documents).toHaveCount(1);
});

test("sales sees what is missing but cannot add it", async ({ page }) => {
	const { id } = await addSentToBerlin();
	const { missing, add } = card(page);
	await open(page, `/invoices/${id}`, "sales");
	await expect(missing).toBeVisible();
	await expect(add).toHaveCount(0);
});

test("an invoice with Polish VAT needs no evidence", async ({ page }) => {
	const { customer } = await addSentToBerlin();
	const { id } = await addInvoice({ customer, status: "sent" });
	await open(page, `/invoices/${id}`);
	await expect(page.getByRole("region", { name: "VAT summary" })).toBeVisible();
	await expect(card(page).section).toHaveCount(0);
});
