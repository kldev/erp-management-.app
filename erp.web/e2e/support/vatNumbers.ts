import { randomInt } from "node:crypto";
import type { Page } from "@playwright/test";
import type { CustomerResponse } from "../../src/api/generated/models";
import { send, signIn } from "./accounts";
import { addCustomer } from "./customers";
import { addOrderInvoice, moveInvoice } from "./invoices";
import { addOrder } from "./orders";
import { ADMIN, API_URL } from "./settings";

export const BERLIN = {
	street: "Hafenstraße 12",
	postalCode: "10115",
	city: "Berlin",
	country: "DE",
} as const;

/** The stand-in for VIES knows no numbers with 6 at the end. */
export const invalidNumber = () => ({
	country: "DE" as const,
	number: `${randomInt(1e7, 1e8)}6`,
});

/** One lamp for 129.99 PLN net to a company in Berlin. The number is still not checked. */
export async function addDraftToBerlin(customer: Partial<Parameters<typeof addCustomer>[0]> = {}) {
	const buyer = await addCustomer({ name: "Bürobedarf Nord", address: BERLIN, ...customer });
	const order = await addOrder({ customer: buyer, deliveryAddress: BERLIN });
	return { ...(await addOrderInvoice(order)), customer: buyer };
}

/** Does not wait for VIES. */
export async function confirmVatNumber({ id }: { id: string }) {
	const admin = await signIn(ADMIN);
	const found = await fetch(`${API_URL}/api/customers/${id}`, { headers: { Cookie: admin } });
	const { version }: CustomerResponse = await found.json();
	const confirmation = { note: "Certificate", version };
	await send(admin, "POST", `/api/customers/${id}/confirm-vat-number`, confirmation);
}

/** Already sent with 0% VAT, so it needs evidence of export. */
export async function addSentToBerlin(customer?: Parameters<typeof addDraftToBerlin>[0]) {
	const draft = await addDraftToBerlin(customer);
	await confirmVatNumber(draft.customer);
	await moveInvoice(draft, "send", 1);
	return draft;
}

type Node = { t: number; s?: unknown; p?: { k: string[]; v: Node[] }; a?: Node[] };

const NOTHING: Node = { t: 2, s: 0 };

/** Only this page does not get the answer of VIES yet. Gives a way to let it come. */
export async function withoutVies(page: Page) {
	const address = "**/_serverFn/**";
	const hide = ({ p, a }: Node) => {
		const [check, expected] = ["vatNumberCheck", "expectedTotals"].map((name) =>
			p?.k.indexOf(name),
		);
		const result = p?.v[check ?? -1]?.p;
		if (p && result) {
			result.v = result.k.map((name) => (name === "status" ? { t: 1, s: "not_checked" } : NOTHING));
			p.v[expected ?? -1] = NOTHING;
		}
		for (const node of [...(p?.v ?? []), ...(a ?? [])]) {
			hide(node);
		}
	};
	await page.route(address, async (route) => {
		if (route.request().method() !== "GET") {
			return route.fallback();
		}
		const response = await route.fetch();
		const text = await response.text();
		if (!text.includes("vatNumberCheck")) {
			return route.fulfill({ response, body: text });
		}
		const answer: Node = JSON.parse(text);
		hide(answer);
		await route.fulfill({ response, body: JSON.stringify(answer) });
	});
	return () => page.unroute(address);
}
