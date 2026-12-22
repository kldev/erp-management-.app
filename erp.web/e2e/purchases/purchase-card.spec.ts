import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import type { Role } from "../../src/api/generated/models";
import { addPerson, type Person, rename } from "../support/accounts";
import { addCategory, addProduct, changeProduct, deactivateProduct } from "../support/catalog";
import { inPln, withoutExchangeRate } from "../support/exchangeRates";
import { addPurchase, movePurchase } from "../support/purchases";
import { SignInScreen } from "../support/SignInScreen";
import { addSupplier } from "../support/suppliers";

const TIME = /\d{1,2} [A-Z][a-z]{2} \d{4}, \d{2}:\d{2}/;

const card = (page: Page) => ({
	heading: page.getByRole("heading", { level: 1 }),
	status: page.getByRole("region", { name: "Status" }).getByRole("status"),
	buttons: page.getByRole("main").getByRole("button"),
	submit: page.getByRole("button", { name: "Submit" }),
	approve: page.getByRole("button", { name: "Approve" }),
	receive: page.getByRole("button", { name: "Receive goods" }),
	cancel: page.getByRole("button", { name: "Cancel purchase" }),
	remove: page.getByRole("button", { name: "Delete draft" }),
	question: page.getByRole("alertdialog"),
	lines: page.getByRole("table", { name: "Products" }).locator("tbody tr"),
	value: (name: string) =>
		page
			.locator("dl > div")
			.filter({ has: page.getByRole("term").filter({ hasText: name }) })
			.getByRole("definition"),
});

async function open(page: Page, address: string, who: Role | Person = "purchasing") {
	await page.goto(address);
	await new SignInScreen(page).signIn(typeof who === "string" ? await addPerson(who) : who);
	await expect(page.getByRole("navigation", { name: "Main" })).toBeVisible();
}

const addGoods = async () =>
	addProduct({
		name: "Lampa biurkowa",
		category: await addCategory({ name: `Biuro ${randomUUID()}` }),
	});

const bought = (
	{ id }: { id: string },
	quantity: number,
	amount = "80.00",
	currency: "PLN" | "EUR" = "PLN",
) => [{ productId: id, quantity, unitCost: { amount, currency } }];

test("shows what is bought, with the names of that moment", async ({ page }) => {
	const lamp = await addGoods();
	const supplier = await addSupplier({ name: "Hurt Lamp" });
	const { id, number } = await addPurchase({ supplier, lines: bought(lamp, 100) });
	await changeProduct(lamp, { name: "Other lamp", cost: { amount: "1.00", currency: "PLN" } });
	const { heading, value, lines } = card(page);
	await open(page, `/purchases/${id}`);

	await expect(heading).toHaveText(number);
	await expect(page.getByRole("navigation", { name: "Path" })).toHaveText(
		`PurchasingPurchases${number}`,
	);
	await expect(value("Author")).toHaveText("Administrator");
	await expect(value("Created")).toHaveText(TIME);
	await expect(lines).toHaveCount(1);
	await expect(lines.getByRole("cell")).toHaveText([
		lamp.sku,
		"Lampa biurkowa",
		"Standard",
		"100",
		"80.00 PLN",
		"8,000.00 PLN",
	]);

	await value("Supplier").getByRole("link", { name: "Hurt Lamp" }).click();
	await expect(page).toHaveURL(`/suppliers/${supplier.id}`);
});

test("the author submits and approves a purchase below the limit", async ({ page }) => {
	const author = await addPerson("purchasing");
	const { id, number } = await addPurchase({
		supplier: await addSupplier({ name: "Hurt" }),
		lines: bought(await addGoods(), 1, "9999.99"),
		author,
	});
	const { status, submit, approve, cancel, remove, buttons, question, value } = card(page);
	await open(page, `/purchases/${id}`, author);
	await expect(status).toHaveText("Draft");
	await expect(approve).toHaveCount(0);

	await submit.click();
	await expect(question).toContainText(`Submit ${number}?`);
	await expect(question).toContainText("Then it waits for an approval.");
	await question.getByRole("button", { name: "Not yet" }).click();
	await expect(question).toHaveCount(0);
	await expect(submit).toBeFocused();
	await expect(status).toHaveText("Draft");
	await submit.click();
	await question.getByRole("button", { name: "Submit" }).click();
	await expect(status).toHaveText("Submitted");
	await expect(status).toBeFocused();
	await expect(value("Submitted")).toHaveText(TIME);
	await expect(remove).toHaveCount(0);

	await approve.click();
	await question.getByRole("button", { name: "Approve" }).click();
	await expect(status).toHaveText("Approved");
	await expect(status).toBeFocused();
	await expect(value("Approved")).toHaveText(new RegExp(`${TIME.source} by ${author.name}`));
	// Only the warehouse receives the goods.
	await expect(buttons).toHaveText(["Cancel purchase"]);

	await cancel.click();
	await question.getByRole("button", { name: "Cancel purchase" }).click();
	await expect(status).toHaveText("Cancelled");
	await expect(value("Cancelled")).toHaveText(TIME);
	await expect(buttons).toHaveCount(0);
});

test("somebody else approves a purchase from the limit up", async ({ page, browser }) => {
	const author = await addPerson("purchasing");
	await rename(author, "Jan Bielecki");
	const { id } = await addPurchase({
		supplier: await addSupplier({ name: "Hurt" }),
		lines: bought(await addGoods(), 1, "10000.00"),
		author,
	});
	const { status, submit, approve, cancel, question } = card(page);
	const explanation = "You wrote this purchase, so someone else has to approve";
	await open(page, `/purchases/${id}`, author);
	await submit.click();
	await expect(question).toContainText("someone other than Jan Bielecki has to approve it");
	await question.getByRole("button", { name: "Submit" }).click();
	await expect(status).toHaveText("Submitted");
	await expect(page.getByText(explanation)).toBeVisible();
	await expect(approve).toHaveCount(0);
	await expect(cancel).toBeEnabled();

	const context = await browser.newContext();
	const other = await context.newPage();
	await open(other, `/purchases/${id}`);
	await expect(other.getByText(explanation)).toHaveCount(0);
	await card(other).approve.click();
	await card(other).question.getByRole("button", { name: "Approve" }).click();
	await expect(card(other).status).toHaveText("Approved");
	await expect(card(other).value("Author")).toHaveText("Jan Bielecki");
	await expect(card(other).value("Approved")).toContainText("by Ewa Nowak");
	await context.close();
});

test("also an administrator cannot approve a large purchase of their own", async ({ page }) => {
	const author = await addPerson("administrator");
	const { id } = await addPurchase({
		supplier: await addSupplier({ name: "Hurt" }),
		lines: bought(await addGoods(), 150),
		status: "submitted",
		author,
	});
	await open(page, `/purchases/${id}`, author);
	await expect(page.getByText("someone else has to approve")).toBeVisible();
	await expect(card(page).buttons).toHaveText(["Cancel purchase"]);
});

test("a purchase in EUR counts the limit in PLN at the rate of its submission", async ({
	page,
}) => {
	const author = await addPerson("purchasing");
	const { id } = await addPurchase({
		supplier: await addSupplier({ name: "Nordlicht Leuchten" }),
		currency: "EUR",
		lines: bought(await addGoods(), 100, "30.00", "EUR"),
		author,
	});
	const { status, submit, approve, question, value } = card(page);
	await open(page, `/purchases/${id}`, author);
	await expect(value("Exchange rate")).toHaveCount(0);
	await expect(page.getByText("Net total in PLN")).toHaveCount(0);
	const bringBack = await withoutExchangeRate(page, { id }, '"submit"');
	const confirm = async () => {
		await submit.click();
		await expect(question).toContainText("large amount at the exchange rate for today, someone");
		await question.getByRole("button", { name: "Submit" }).click();
	};

	await confirm();
	await expect(page.getByRole("alert")).toContainText("There is no exchange rate for today yet");
	await expect(status).toHaveText("Draft");
	await bringBack();
	await confirm();
	await expect(status).toHaveText("Submitted");
	await expect(page.getByRole("alert")).toHaveCount(0);
	await expect(value("Exchange rate")).toHaveText(
		/^1 EUR = 4\.\d{4} PLN, NBP table \d{3}\/A\/NBP\/\d{4} of \d{1,2} [A-Z][a-z]{2} \d{4}$/,
	);
	const [, rate = ""] = /= ([\d.]+) PLN/.exec(await value("Exchange rate").innerText()) ?? [];
	const inZloty = inPln("3000.00", rate).replace(/(\d{3}\.)/, ",$1");
	await expect(page.getByText("Net total3,000.00 EUR")).toBeVisible();
	await expect(page.getByText(`Net total in PLN${inZloty} PLN`)).toBeVisible();
	await expect(page.getByText("You wrote this purchase, so someone else")).toBeVisible();
	await expect(approve).toHaveCount(0);
});

test("the warehouse receives the goods into stock", async ({ page }) => {
	const lamp = await addGoods();
	const chair = await addGoods();
	const { id, number } = await addPurchase({
		supplier: await addSupplier({ name: "Hurt Lamp" }),
		lines: [...bought(lamp, 100), ...bought(chair, 1100, "1.00")],
		status: "submitted",
		author: await addPerson("purchasing"),
	});
	const { status, receive, buttons, question, value, lines } = card(page);
	const stock = page.getByRole("table", { name: "Movements" }).locator("tbody tr");
	await open(page, `/purchases/${id}`, "warehouse");
	await expect(status).toHaveText("Submitted");
	await expect(buttons).toHaveCount(0);
	await expect(value("Supplier")).toHaveText("Hurt Lamp");
	await expect(value("Supplier").getByRole("link")).toHaveCount(0);
	// The page of the product is already in memory, without the goods.
	await lines.first().getByRole("link").click();
	await expect(page).toHaveURL(`/products/${lamp.id}`);
	await expect(page.getByRole("heading", { level: 1 })).toHaveText("Lampa biurkowa");
	await expect(stock).toHaveCount(0);

	await movePurchase({ id }, "approve", 2);
	await page.goBack();
	await page.reload();
	await expect(buttons).toHaveText(["Receive goods"]);
	await receive.click();
	await expect(question).toContainText(`Receive the goods of ${number}?`);
	await expect(question).toContainText("1,200 pieces go into stock.");
	await question.getByRole("button", { name: "Receive goods" }).click();
	await expect(status).toHaveText("Received");
	await expect(status).toBeFocused();
	await expect(value("Received")).toHaveText(new RegExp(`${TIME.source} by Ewa Nowak`));
	await expect(buttons).toHaveCount(0);

	await lines.first().getByRole("link").click();
	await expect(stock).toHaveCount(1);
	await expect(stock).toContainText("+100");
	await stock.getByRole("link", { name: number }).click();
	await expect(page).toHaveURL(`/purchases/${id}`);
});

test("sales sees in the stock only the number of the purchase", async ({ page }) => {
	const lamp = await addGoods();
	const { number } = await addPurchase({
		supplier: await addSupplier({ name: "Hurt" }),
		lines: bought(lamp, 10),
		status: "received",
	});
	await open(page, `/products/${lamp.id}`, "sales");
	const stock = page.getByRole("table", { name: "Movements" }).locator("tbody tr");
	await expect(stock).toContainText(number);
	await expect(stock.getByRole("link")).toHaveCount(0);
});

test("a deleted draft is gone and the list says so once", async ({ page }) => {
	const supplier = await addSupplier({ name: `Hurt ${randomUUID().slice(0, 8)}` });
	const { id, number } = await addPurchase({ supplier });
	const { heading, remove, question } = card(page);
	const notice = page.getByText(`The draft ${number} has been deleted.`);
	await open(page, `/purchases?supplierId=${supplier.id}`);
	await page.getByRole("link", { name: number }).click();

	await remove.click();
	await question.getByRole("button", { name: "Keep draft" }).click();
	await expect(question).toHaveCount(0);
	await expect(remove).toBeFocused();
	await remove.click();
	await question.getByRole("button", { name: "Delete draft" }).click();

	await expect(page).toHaveURL("/purchases");
	await expect(notice).toBeVisible();
	await page.getByRole("searchbox").fill(number);
	await expect(page.getByText("No purchases match these filters.")).toBeVisible();
	await page.reload();
	await expect(notice).toHaveCount(0);

	expect((await page.goto(`/purchases/${id}`))?.status()).toBe(404);
	await expect(heading).toHaveText("Page not found");
});

test("a draft with an inactive product says which one stands in the way", async ({ page }) => {
	const lamp = await addGoods();
	const chair = await addGoods();
	const { id } = await addPurchase({
		supplier: await addSupplier({ name: "Hurt" }),
		lines: [...bought(lamp, 1), ...bought(chair, 1)],
	});
	await deactivateProduct(chair);
	const { status, submit, question, lines } = card(page);
	await open(page, `/purchases/${id}`);
	await expect(lines.first()).not.toContainText("Inactive");
	await expect(lines.last()).toContainText("Inactive");

	await submit.click();
	await question.getByRole("button", { name: "Submit" }).click();
	await expect(page.getByRole("alert")).toContainText("One of the products is no longer sold.");
	await expect(status).toHaveText("Draft");
	await expect(submit).toBeEnabled();
});

test("somebody cancels the purchase while its page is open", async ({ page }) => {
	const purchase = await addPurchase({
		supplier: await addSupplier({ name: "Hurt" }),
		status: "submitted",
	});
	const { status, approve, question } = card(page);
	await open(page, `/purchases/${purchase.id}`);
	await expect(status).toHaveText("Submitted");
	await movePurchase(purchase, "cancel", 2);

	await approve.click();
	await question.getByRole("button", { name: "Approve" }).click();
	await expect(page.getByRole("alert")).toContainText("Someone changed this in the meantime.");
	await expect(approve).toBeDisabled();
	await page.getByRole("button", { name: "Load current data" }).click();

	await expect(page.getByRole("alert")).toHaveCount(0);
	await expect(status).toHaveText("Cancelled");
	await expect(status).toBeFocused();
	await expect(approve).toHaveCount(0);
});

test("sales has no access to a purchase", async ({ page }) => {
	const { id, number } = await addPurchase({ supplier: await addSupplier({ name: "Hurt" }) });
	await open(page, `/purchases/${id}`, "sales");

	await expect(card(page).heading).toHaveText("You have no access to this page");
	await expect(page.getByText(number)).toHaveCount(0);
});

test("a purchase that does not exist is not found", async ({ page }) => {
	const missing = [randomUUID(), "not-an-identifier", "..%2Faccounts"];
	await open(page, `/purchases/${missing[0]}`);
	for (const id of missing) {
		const answer = await page.goto(`/purchases/${id}`);
		expect(answer?.status(), id).toBe(404);
		await expect(card(page).heading).toHaveText("Page not found");
	}
});

test("on a phone each product is a card", async ({ page }) => {
	await page.setViewportSize({ width: 360, height: 740 });
	const lamp = await addGoods();
	const { id } = await addPurchase({
		supplier: await addSupplier({ name: "Hurt" }),
		lines: bought(lamp, 30),
	});
	await page.goto(`/purchases/${id}`);
	await new SignInScreen(page).signIn(await addPerson("warehouse"));

	const line = page.getByRole("list", { name: "Products" }).getByRole("listitem");
	await expect(line).toHaveCount(1);
	for (const text of ["Lampa biurkowa", lamp.sku, "30 × 80.00 PLN", "2,400.00 PLN"]) {
		await expect(line).toContainText(text);
	}
});
