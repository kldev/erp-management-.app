import type {
	CreatedResponse,
	CreateInvoiceRequest,
	InvoiceStatus,
	SentInvoiceResponse,
} from "../../src/api/generated/models";
import { send, signIn } from "./accounts";
import { ADMIN } from "./settings";

type NewInvoice = {
	customer: { id: string };
	currency?: CreateInvoiceRequest["currency"];
	/** Without lines: one service for 100.00 net. */
	lines?: CreateInvoiceRequest["lines"];
	status?: InvoiceStatus;
	/** By default in 14 days. */
	dueDate?: string;
};

const MOVES: Record<InvoiceStatus, string[]> = {
	draft: [],
	sent: ["send"],
	paid: ["send", "pay"],
	cancelled: ["send", "cancel"],
};

/** The one invoice that is already in the database, because nobody can send an overdue one. */
export const OVERDUE = { number: "INV-2020-00001", buyerName: "Zaległy Klient" };

/** A day counted from today, as it is in Poland. */
export function dayFromToday(days: number) {
	const day = new Date(Date.now() + days * 86_400_000);
	return new Intl.DateTimeFormat("sv-SE", { timeZone: "Europe/Warsaw" }).format(day);
}

/** As the field of a date shows it. */
export function dayText(day: string) {
	const [year, month, date] = day.split("-").map(Number);
	const name = "Jan Feb Mar Apr May Jun Jul Aug Sep Oct Nov Dec".split(" ")[(month ?? 0) - 1];
	return `${date} ${name} ${year}`;
}

export async function addInvoice({
	customer,
	currency = "PLN",
	lines,
	status = "draft",
	dueDate = dayFromToday(14),
}: NewInvoice) {
	const invoice: CreateInvoiceRequest = {
		customerId: customer.id,
		currency,
		dueDate,
		lines: lines ?? [
			{
				name: "Assembly",
				vatCategory: "standard",
				quantity: 1,
				unitPrice: { amount: "100.00", currency },
			},
		],
	};
	return move(await send(await signIn(ADMIN), "POST", "/api/invoices", invoice), status);
}

export async function addOrderInvoice(order: { id: string }, status: InvoiceStatus = "draft") {
	const invoice = { orderId: order.id, dueDate: dayFromToday(14) };
	return move(await send(await signIn(ADMIN), "POST", "/api/invoices/from-order", invoice), status);
}

/** Somebody else moves an invoice. */
export async function moveInvoice(
	{ id }: { id: string },
	name: "send" | "pay" | "cancel",
	version: number,
) {
	await send(await signIn(ADMIN), "POST", `/api/invoices/${id}/${name}`, { version });
}

/** Somebody else changes a draft. */
export async function changeDueDate({ id }: { id: string }, dueDate: string, version: number) {
	await send(await signIn(ADMIN), "PUT", `/api/invoices/${id}/due-date`, { dueDate, version });
}

/** The number of a draft is an empty text. */
async function move(response: Response, status: InvoiceStatus) {
	const { id, version }: CreatedResponse = await response.json();
	const admin = await signIn(ADMIN);
	let number = "";
	for (const [index, name] of MOVES[status].entries()) {
		const moved = await send(admin, "POST", `/api/invoices/${id}/${name}`, {
			version: version + index,
		});
		if (name === "send") {
			number = ((await moved.json()) as SentInvoiceResponse).number;
		}
	}
	return { id, number };
}
