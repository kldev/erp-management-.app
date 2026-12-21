import { randomUUID } from "node:crypto";
import type {
	CreatedOrderResponse,
	CreateOrderRequest,
	OrderStatus,
} from "../src/api/generated/models";
import { send, signIn } from "./accounts";
import { addCategory, addProduct } from "./catalog";
import { ADMIN } from "./settings";

type NewOrder = {
	customer: { id: string };
	/** Without products a new one is ordered, enough of it in stock. */
	lines?: CreateOrderRequest["lines"];
	status?: OrderStatus;
};

const MOVES: Record<OrderStatus, string[]> = {
	pending: [],
	shipped: ["ship"],
	delivered: ["ship", "deliver"],
	cancelled: ["cancel"],
};

/** Without lines: one piece for 129.99 PLN. */
export async function addOrder({ customer, lines, status = "pending" }: NewOrder) {
	const admin = await signIn(ADMIN);
	const order: CreateOrderRequest = {
		customerId: customer.id,
		pickup: true,
		deliveryAddress: null,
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

async function addLamp() {
	const category = await addCategory({ name: `Lamps ${randomUUID()}` });
	return addProduct({ name: "Lamp", category, stock: 10 });
}
