import { randomUUID } from "node:crypto";
import type {
	CreatedOrderResponse,
	CreateOrderRequest,
	OrderStatus,
} from "../../src/api/generated/models";
import { send, signIn } from "./accounts";
import { addCategory, addProduct } from "./catalog";
import { ADMIN } from "./settings";

type NewOrder = {
	customer: { id: string };
	currency?: CreateOrderRequest["currency"];
	/** Without products a new one is ordered, enough of it in stock. */
	lines?: CreateOrderRequest["lines"];
	status?: OrderStatus;
	/** Without an address the customer picks the goods up. */
	deliveryAddress?: CreateOrderRequest["deliveryAddress"];
};

const MOVES: Record<OrderStatus, string[]> = {
	pending: [],
	shipped: ["ship"],
	delivered: ["ship", "deliver"],
	cancelled: ["cancel"],
};

/** Without lines: one piece for 129.99 PLN. */
export async function addOrder({
	customer,
	currency = "PLN",
	lines,
	status = "pending",
	deliveryAddress = null,
}: NewOrder) {
	const admin = await signIn(ADMIN);
	const order: CreateOrderRequest = {
		customerId: customer.id,
		currency,
		pickup: deliveryAddress === null,
		deliveryAddress,
		lines: lines ?? [{ productId: (await addLamp()).id, quantity: 1, discount: "" }],
	};
	const response = await send(admin, "POST", "/api/orders", order, {
		"Idempotency-Key": randomUUID(),
	});
	const { id, number, version }: CreatedOrderResponse = await response.json();
	for (const [index, move] of MOVES[status].entries()) {
		await send(admin, "POST", `/api/orders/${id}/${move}`, { version: version + index });
	}
	return { id, number };
}

/** Somebody else moves a new order. */
export async function moveOrder({ id }: { id: string }, move: "ship" | "cancel") {
	await send(await signIn(ADMIN), "POST", `/api/orders/${id}/${move}`, { version: 1 });
}

async function addLamp() {
	const category = await addCategory({ name: `Lamps ${randomUUID()}` });
	return addProduct({ name: "Lamp", category, stock: 10 });
}
