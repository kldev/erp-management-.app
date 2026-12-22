import { expect, test } from "@playwright/test";
import { check, onEachDevice } from "../support/accessibility";
import { addNewcomer } from "../support/accounts";
import { SignInScreen } from "../support/SignInScreen";

onEachDevice(() => {
	test("pages before the application are accessible", async ({ page }) => {
		const ewa = await addNewcomer("finance");
		const screen = new SignInScreen(page);
		await page.goto("/sign-in?reason=expired");
		await expect(screen.submit).toBeVisible();
		await check(page, "sign-in");

		await screen.signIn({ ...ewa, password: "wrong" });
		await expect(page.getByRole("alert")).toBeVisible();
		await check(page, "refused sign-in");

		await screen.signIn(ewa);
		const change = page.getByRole("button", { name: "Change password" });
		await change.click();
		await expect(page.getByText("This field is required.")).toHaveCount(3);
		await check(page, "temporary password");
	});
});
