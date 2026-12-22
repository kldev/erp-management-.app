import { randomUUID } from "node:crypto";
import type { Page } from "@playwright/test";

/**
 * Only this page learns that there is no rate, because all tests share the real one. The answer is
 * a real refusal, of something unknown, with the code changed. Gives a way to bring the rate back.
 * Only requests with the given text need the rate.
 */
export async function withoutExchangeRate(page: Page, { id }: { id: string }, text = '"EUR"') {
	const address = "**/_serverFn/**";
	await page.route(address, async (route) => {
		const body = route.request().postData();
		if (!body?.includes(text)) {
			return route.continue();
		}
		const response = await route.fetch({ postData: body.replaceAll(id, randomUUID()) });
		const refusal = await response.text();
		await route.fulfill({
			response,
			body: refusal.replace(/general\.(invalid_data|not_found)/g, "tax.exchange_rate_missing"),
		});
	});
	return () => page.unroute(address);
}

const digits = (text: string) => BigInt(text.replace(".", ""));

/** An amount in EUR at this rate, e.g. "103.50" at "4.3000" is "445.05". Halves go up. */
export function inPln(amount: string, rate: string) {
	const grosze = (digits(amount) * digits(rate) + 5_000n) / 10_000n;
	return `${grosze / 100n}.${String(grosze % 100n).padStart(2, "0")}`;
}

/** An amount in PLN at this rate, e.g. "129.99" at "4.3000" is "30.23". Halves go up. */
export function inEuro(amount: string, rate: string) {
	const [cents, tenThousandths] = [digits(amount), digits(rate)];
	const euroCents = (cents * 20_000n + tenThousandths) / (tenThousandths * 2n);
	return `${euroCents / 100n}.${String(euroCents % 100n).padStart(2, "0")}`;
}
