import type { Page } from "@playwright/test";
import { refuse } from "./refusals";

/** Only this page learns that there is no rate. Only requests with the given text need it. */
export function withoutExchangeRate(page: Page, { id }: { id: string }, text = '"EUR"') {
	return refuse(page, { id, text, code: "tax.exchange_rate_missing" });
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
