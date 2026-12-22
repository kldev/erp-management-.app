import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import { addPerson } from "../support/accounts";
import { addPurchase } from "../support/purchases";
import { SignInScreen } from "../support/SignInScreen";
import { addSupplier } from "../support/suppliers";

const ownName = (name: string) => `${name} ${randomUUID().slice(0, 8)}`;

const purchases = (page: Page) => {
	const section = page.getByRole("region", { name: "Latest purchases" });
	return {
		section,
		rows: section.getByRole("table", { name: "Purchases" }).locator("tbody tr"),
		all: section.getByRole("link", { name: "All purchases from this supplier" }),
		add: section.getByRole("link", { name: "New purchase" }),
	};
};

async function open(page: Page, address: string) {
	await page.goto(address);
	await new SignInScreen(page).signIn(await addPerson("purchasing"));
	await expect(purchases(page).section).toBeVisible();
}

test("shows the five newest purchases from the supplier and leads to all of them", async ({
	page,
}) => {
	const supplier = await addSupplier({ name: ownName("Hurt") });
	await addPurchase({ supplier: await addSupplier({ name: ownName("Other") }) });
	const numbers: string[] = [];
	for (let i = 0; i < 6; i++) {
		numbers.unshift((await addPurchase({ supplier })).number);
	}
	const { rows, all } = purchases(page);
	await open(page, `/suppliers/${supplier.id}`);

	await expect(rows.getByRole("link")).toHaveText(numbers.slice(0, 5));
	await expect(rows.first().getByRole("cell")).toHaveText([
		numbers[0] ?? "",
		/^\d{1,2} [A-Z][a-z]{2} \d{4}, \d{2}:\d{2}$/,
		"Draft",
		"80.00 PLN",
	]);
	await all.click();
	await expect(page).toHaveURL(`/purchases?supplierId=${supplier.id}`);
	await expect(page.getByText(`Only purchases from ${supplier.name}`)).toBeVisible();
	await expect(page.getByRole("table", { name: "Purchases" }).locator("tbody tr")).toHaveCount(6);
});

test("a new purchase starts with this supplier", async ({ page }) => {
	const supplier = await addSupplier({ name: ownName("Hurt") });
	const { section, add } = purchases(page);
	await open(page, `/suppliers/${supplier.id}`);
	await expect(section).toContainText("Nothing has been bought from this supplier yet.");

	await add.click();
	await expect(page.locator("h1")).toHaveText("New purchase");
	await expect(page.getByRole("button", { name: `Remove ${supplier.name}` })).toBeVisible();
});

test("nothing new is bought from an inactive supplier", async ({ page }) => {
	const supplier = await addSupplier({ name: ownName("Hurt"), inactive: true });
	const { section, add } = purchases(page);
	await open(page, `/suppliers/${supplier.id}`);
	await expect(section).toContainText("Nothing has been bought");
	await expect(add).toHaveCount(0);
});

test("on a phone each purchase is a card without the name of the supplier", async ({ page }) => {
	await page.setViewportSize({ width: 360, height: 740 });
	const supplier = await addSupplier({ name: ownName("Hurt") });
	const { number } = await addPurchase({ supplier, status: "approved" });
	await open(page, `/suppliers/${supplier.id}`);

	const card = page.getByRole("list", { name: "Purchases" }).getByRole("listitem");
	await expect(card).toHaveCount(1);
	for (const text of [number, "Approved", "80.00 PLN"]) {
		await expect(card).toContainText(text);
	}
	await expect(card).not.toContainText(supplier.name);
});
