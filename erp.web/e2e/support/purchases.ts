import { randomUUID } from "node:crypto";
import type {
	CreatedPurchaseResponse,
	CreatePurchaseRequest,
	PurchaseOrderStatus,
} from "../../src/api/generated/models";
import { send, signIn } from "./accounts";
import { addCategory, addProduct } from "./catalog";
import { ADMIN } from "./settings";

type NewPurchase = {
	supplier: { id: string };
	/** Without them one piece of a new product is bought. */
	lines?: CreatePurchaseRequest["lines"];
	status?: PurchaseOrderStatus;
};

const MOVES: Record<PurchaseOrderStatus, string[]> = {
	draft: [],
	submitted: ["submit"],
	approved: ["submit", "approve"],
	received: ["submit", "approve", "receive"],
	cancelled: ["submit", "cancel"],
};

/** Without lines: one piece for 80.00 PLN. The author approves it, so a larger one can only be submitted. */
export async function addPurchase({ supplier, lines, status = "draft" }: NewPurchase) {
	const admin = await signIn(ADMIN);
	const purchase: CreatePurchaseRequest = {
		supplierId: supplier.id,
		lines: lines ?? [
			{
				productId: (await addLamp()).id,
				quantity: 1,
				unitCost: { amount: "80.00", currency: "PLN" },
			},
		],
	};
	const response = await send(admin, "POST", "/api/purchases", purchase, {
		"Idempotency-Key": randomUUID(),
	});
	const { id, number }: CreatedPurchaseResponse = await response.json();
	for (const [index, move] of MOVES[status].entries()) {
		await send(admin, "POST", `/api/purchases/${id}/${move}`, { version: 1 + index });
	}
	return { id, number };
}

async function addLamp() {
	return addProduct({
		name: "Lamp",
		category: await addCategory({ name: `Lamps ${randomUUID()}` }),
	});
}
