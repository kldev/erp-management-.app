import { randomUUID } from "node:crypto";
import type {
	CreatedPurchaseResponse,
	CreatePurchaseRequest,
	PurchaseOrderStatus,
} from "../../src/api/generated/models";
import { type Person, send, signIn } from "./accounts";
import { addCategory, addProduct } from "./catalog";
import { ADMIN } from "./settings";

type NewPurchase = {
	supplier: { id: string };
	/** Without them one piece of a new product is bought. */
	lines?: CreatePurchaseRequest["lines"];
	status?: PurchaseOrderStatus;
	/** The administrator, unless somebody else is given. */
	author?: Person;
};

const MOVES: Record<PurchaseOrderStatus, string[]> = {
	draft: [],
	submitted: ["submit"],
	approved: ["submit", "approve"],
	received: ["submit", "approve", "receive"],
	cancelled: ["submit", "cancel"],
};

/** Without lines: one piece for 80.00 PLN. The administrator makes the moves, so cannot approve a large one of their own. */
export async function addPurchase({ supplier, lines, status = "draft", author }: NewPurchase) {
	const admin = await signIn(ADMIN);
	const purchase: CreatePurchaseRequest = {
		supplierId: supplier.id,
		currency: "PLN",
		lines: lines ?? [
			{
				productId: (await addLamp()).id,
				quantity: 1,
				unitCost: { amount: "80.00", currency: "PLN" },
			},
		],
	};
	const cookie = author ? await signIn(author) : admin;
	const response = await send(cookie, "POST", "/api/purchases", purchase, {
		"Idempotency-Key": randomUUID(),
	});
	const { id, number }: CreatedPurchaseResponse = await response.json();
	for (const [index, move] of MOVES[status].entries()) {
		await send(admin, "POST", `/api/purchases/${id}/${move}`, { version: 1 + index });
	}
	return { id, number };
}

/** Somebody else moves a purchase. */
export async function movePurchase(
	{ id }: { id: string },
	move: "submit" | "approve" | "cancel",
	version = 1,
) {
	await send(await signIn(ADMIN), "POST", `/api/purchases/${id}/${move}`, { version });
}

/** Somebody else changes the content of a draft. */
export async function changePurchase(
	{ id }: { id: string },
	change: CreatePurchaseRequest,
	version = 1,
) {
	await send(await signIn(ADMIN), "PUT", `/api/purchases/${id}`, { ...change, version });
}

async function addLamp() {
	return addProduct({
		name: "Lamp",
		category: await addCategory({ name: `Lamps ${randomUUID()}` }),
	});
}
