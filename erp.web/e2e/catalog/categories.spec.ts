import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import type { Role } from "../../src/api/generated/models";
import { addPerson } from "../support/accounts";
import { addCategory, renameCategory } from "../support/catalog";
import { SignInScreen } from "../support/SignInScreen";

async function open(page: Page, role: Role) {
	await page.goto("/categories");
	await new SignInScreen(page).signIn(await addPerson(role));
	await expect(page.getByRole("heading", { level: 1 })).toHaveText("Categories");
}

const row = (page: Page, name: string) => {
	const line = page.getByRole("table", { name: "Categories" }).getByRole("row", { name });
	return {
		line,
		rename: line.getByRole("button", { name: "Rename" }),
		deactivate: line.getByRole("button", { name: "Deactivate" }),
		activate: line.getByRole("button", { name: "Activate" }),
	};
};

const dialog = (page: Page) => {
	const window = page.getByRole("dialog");
	return {
		window,
		name: window.getByRole("textbox", { name: "Name" }),
		create: window.getByRole("button", { name: "Create category" }),
		save: window.getByRole("button", { name: "Save name" }),
	};
};

test("a warehouse keeper adds, renames, deactivates and activates a category", async ({ page }) => {
	const first = `Lampy ${randomUUID()}`;
	const second = `Oświetlenie ${randomUUID()}`;
	const { window, name, create, save } = dialog(page);
	await open(page, "warehouse");

	await page.getByRole("button", { name: "New category" }).click();
	await expect(name).toBeFocused();
	await name.fill(first);
	await create.click();
	await expect(window).toHaveCount(0);
	await expect(page.getByText(`The category ${first} has been created.`)).toBeVisible();
	await expect(row(page, first).line).toContainText("Active");

	await row(page, first).rename.click();
	await expect(name).toHaveValue(first);
	await name.fill(second);
	await save.click();
	await expect(window).toHaveCount(0);
	await expect(row(page, first).line).toHaveCount(0);
	await expect(row(page, second).rename).toBeFocused();

	const { line, deactivate, activate } = row(page, second);
	await deactivate.click();
	await expect(line).toContainText("Inactive");
	await expect(activate).toBeFocused();
	await page.keyboard.press("Enter");
	await expect(deactivate).toBeEnabled();
	await page.reload();
	await expect(deactivate).toBeVisible();
});

test("a refused name keeps the typed text", async ({ page }) => {
	const id = randomUUID();
	await addCategory({ name: `Łóżka ${id}`, inactive: true });
	const { window, name, create } = dialog(page);
	await open(page, "warehouse");
	await page.getByRole("button", { name: "New category" }).click();

	await name.fill("  ");
	await create.click();
	await expect(name).toHaveAccessibleDescription("This field is required.");
	await expect(name).toBeFocused();

	await name.fill("a".repeat(101));
	await create.click();
	await expect(name).toHaveAccessibleDescription("This text is too long.");

	const taken = `ŁÓŻKA ${id}`;
	await name.fill(taken);
	await create.click();
	await expect(name).toHaveAccessibleDescription("Another category already has this name.");
	await expect(name).toHaveValue(taken);

	await page.keyboard.press("Escape");
	await page.getByRole("button", { name: "Discard" }).click();
	await expect(window).toHaveCount(0);
});

test("a change of somebody else is noticed when renaming", async ({ page }) => {
	const category = await addCategory({ name: `Lampy ${randomUUID()}` });
	const theirs = `Lampki ${randomUUID()}`;
	const mine = `Światło ${randomUUID()}`;
	const { window, name, save } = dialog(page);
	await open(page, "warehouse");
	await row(page, category.name).rename.click();
	await name.fill(mine);
	await renameCategory(category, theirs);
	await save.click();

	await expect(window.getByRole("alert")).toContainText("What you entered is still here.");
	await expect(name).toHaveValue(mine);
	await window.getByRole("button", { name: "Load current data" }).click();
	await expect(name).toHaveValue(theirs);
	await expect(name).toBeFocused();

	await name.fill(mine);
	await save.click();
	await expect(window).toHaveCount(0);
	await expect(row(page, mine).line).toBeVisible();
});

test("a change of somebody else is noticed when deactivating", async ({ page }) => {
	const category = await addCategory({ name: `Lampy ${randomUUID()}` });
	const theirs = `Lampki ${randomUUID()}`;
	await open(page, "warehouse");
	await expect(row(page, category.name).deactivate).toBeVisible();
	await renameCategory(category, theirs);
	await row(page, category.name).deactivate.click();

	await expect(page.getByRole("alert")).toContainText("Someone changed this in the meantime.");
	await page.getByRole("button", { name: "Load current data" }).click();
	await expect(page.getByRole("alert")).toHaveCount(0);
	await row(page, theirs).deactivate.click();
	await expect(row(page, theirs).line).toContainText("Inactive");
});

test("sales only reads", async ({ page }) => {
	const { name } = await addCategory({ name: `Lampy ${randomUUID()}`, inactive: true });
	await open(page, "sales");

	await expect(row(page, name).line).toContainText("Inactive");
	await expect(page.getByRole("main").getByRole("button")).toHaveCount(0);
	await expect(page.getByRole("columnheader")).toHaveText(["Name", "Status"]);
});
