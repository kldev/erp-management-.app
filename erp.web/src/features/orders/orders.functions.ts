import { createServerFn } from "@tanstack/react-start";
import {
	cancelOrder,
	deliverOrder,
	getOrder,
	listOrders,
	shipOrder,
} from "#/api/generated/endpoints/orders/orders";
import { pageParams } from "#/api/page";
import { orderFiltersSchema, orderIdSchema, orderMoveSchema } from "#/features/orders/schemas";

export const listOrdersFn = createServerFn({ method: "GET" })
	.validator(orderFiltersSchema)
	.handler(({ data: { page, ...filters } }) => listOrders({ ...filters, ...pageParams(page) }));

export const getOrderFn = createServerFn({ method: "GET" })
	.validator(orderIdSchema)
	.handler(({ data: id }) => getOrder(id));

const MOVES = { ship: shipOrder, deliver: deliverOrder, cancel: cancelOrder };

export const moveOrderFn = createServerFn({ method: "POST" })
	.validator(orderMoveSchema)
	.handler(({ data: { id, move, version } }) => MOVES[move](id, { version }));
