import { expect, test } from "@playwright/test";
import { addPerson } from "../support/accounts";
import { OVERDUE } from "../support/invoices";
import { tabTo } from "../support/keyboard";
import { SignInScreen } from "../support/SignInScreen";

test("goes from a tile to the reports and chooses a period without a mouse", async ({ page }) => {
	const { keyboard } = page;
	const field = (name: string) => page.getByRole("textbox", { name });
	const report = (name: string) =>
		page.getByRole("navigation", { name: "Main" }).getByRole("link", { name });
	const title = page.getByRole("heading", { level: 1 });
	await page.goto("/");
	await new SignInScreen(page).signIn(await addPerson("finance"));
	const today = page.getByRole("region", { name: "Today" });
	await tabTo(page, today.getByRole("link", { name: "Sales this month" }));
	await keyboard.press("Enter");
	await expect(title).toHaveText("Sales");

	await tabTo(page, field("From"));
	await keyboard.press("ControlOrMeta+a");
	await keyboard.type("nonsense");
	await keyboard.press("Enter");
	await expect(field("From")).toBeFocused();
	await expect(field("From")).toHaveAttribute("aria-invalid", "true");
	await keyboard.press("ControlOrMeta+a");
	await keyboard.type("1.01.2020");
	await tabTo(page, field("To"));
	await keyboard.press("ControlOrMeta+a");
	await keyboard.type("29.02.2020");
	await keyboard.press("Enter");
	await expect(page).toHaveURL("/reports/sales?from=2020-01-01&to=2020-02-29");
	await expect(field("To")).toBeFocused();
	const buyer = page.getByRole("link", { name: OVERDUE.buyerName });
	await expect(buyer).toBeVisible();

	const previous = page.getByRole("link", { name: "Previous month" });
	await tabTo(page, previous);
	await keyboard.press("Enter");
	await expect(previous).toHaveAttribute("aria-current", "page");
	await expect(previous).toBeFocused();
	await expect(buyer).toHaveCount(0);

	await tabTo(page, report("Stock value"));
	await keyboard.press("Enter");
	await expect(title).toHaveText("Stock value");
	await tabTo(page, report("Receivables"));
	await keyboard.press("Enter");
	await expect(title).toHaveText("Receivables");
	await tabTo(page, page.getByRole("main").getByRole("link").first());
	await keyboard.press("Enter");
	await expect(page).toHaveURL(/\/customers\//);
});
