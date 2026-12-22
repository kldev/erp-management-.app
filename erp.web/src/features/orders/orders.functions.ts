import { createServerFn } from "@tanstack/react-start";
import {
	cancelOrder,
	createOrder,
	deliverOrder,
	getOrder,
	listOrders,
	previewOrder,
	shipOrder,
} from "#/api/generated/endpoints/orders/orders";
import { pageParams } from "#/api/page";
import {
	createOrderSchema,
	orderFiltersSchema,
	orderIdSchema,
	orderMoveSchema,
	orderPreviewSchema,
} from "#/features/orders/schemas";

export const listOrdersFn = createServerFn({ method: "GET" })
	.validator(orderFiltersSchema)
	.handler(({ data: { page, ...filters } }) => listOrders({ ...filters, ...pageParams(page) }));

export const getOrderFn = createServerFn({ method: "GET" })
	.validator(orderIdSchema)
	.handler(({ data: id }) => getOrder(id));

/** Saves nothing. It is a POST only because the lines would not fit in an address. */
export const previewOrderFn = createServerFn({ method: "POST" })
	.validator(orderPreviewSchema)
	.handler(({ data }) => previewOrder(data));

export const createOrderFn = createServerFn({ method: "POST" })
	.validator(createOrderSchema)
	.handler(({ data: { key, order } }) =>
		createOrder(order, { headers: { "Idempotency-Key": key } }),
	);

const MOVES = { ship: shipOrder, deliver: deliverOrder, cancel: cancelOrder };

export const moveOrderFn = createServerFn({ method: "POST" })
	.validator(orderMoveSchema)
	.handler(({ data: { id, move, version } }) => MOVES[move](id, { version }));
