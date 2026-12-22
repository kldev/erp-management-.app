import { randomUUID } from "node:crypto";
import type { Page } from "@playwright/test";

/**
 * Only this page learns that there is no rate, because all tests share the real one. The answer is
 * a real refusal, of an unknown product, with the code changed. Gives a way to bring the rate back.
 */
export async function withoutExchangeRate(page: Page, product: { id: string }) {
	const address = "**/_serverFn/**";
	await page.route(address, async (route) => {
		const body = route.request().postData();
		if (!body?.includes('"EUR"')) {
			return route.continue();
		}
		const response = await route.fetch({ postData: body.replaceAll(product.id, randomUUID()) });
		const text = await response.text();
		await route.fulfill({
			response,
			body: text.replaceAll("general.invalid_data", "tax.exchange_rate_missing"),
		});
	});
	return () => page.unroute(address);
}

/** An amount in PLN at this rate, e.g. "129.99" at "4.3000" is "30.23". Halves go up. */
export function inEuro(amount: string, rate: string) {
	const digits = (text: string) => BigInt(text.replace(".", ""));
	const [cents, tenThousandths] = [digits(amount), digits(rate)];
	const euroCents = (cents * 20_000n + tenThousandths) / (tenThousandths * 2n);
	return `${euroCents / 100n}.${String(euroCents % 100n).padStart(2, "0")}`;
}
