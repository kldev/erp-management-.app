import { randomUUID } from "node:crypto";
import type { Page } from "@playwright/test";
import type { RefusalCode } from "../../src/api/generated/models";

type Refusal = {
	/** Something in the request, which gets lost on the way to the API. */
	id: string;
	/** Only requests with this text are refused. */
	text: string;
	code: RefusalCode;
};

/**
 * Only this page gets the refusal, for reasons that all tests share. The answer is a real refusal,
 * of something unknown, with the code changed. Gives a way to stop it.
 */
export async function refuse(page: Page, { id, text, code }: Refusal) {
	const address = "**/_serverFn/**";
	await page.route(address, async (route) => {
		const body = route.request().postData();
		if (!body?.includes(text)) {
			return route.fallback();
		}
		const response = await route.fetch({ postData: body.replaceAll(id, randomUUID()) });
		const refusal = await response.text();
		await route.fulfill({
			response,
			body: refusal.replace(/general\.(invalid_data|not_found)/g, code),
		});
	});
	return () => page.unroute(address);
}
