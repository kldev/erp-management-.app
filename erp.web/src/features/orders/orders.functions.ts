import { createServerFn } from "@tanstack/react-start";
import { listOrders } from "#/api/generated/endpoints/orders/orders";
import { pageParams } from "#/api/page";
import { orderFiltersSchema } from "#/features/orders/schemas";

export const listOrdersFn = createServerFn({ method: "GET" })
	.validator(orderFiltersSchema)
	.handler(({ data: { page, ...filters } }) => listOrders({ ...filters, ...pageParams(page) }));
