import { createServerFn } from "@tanstack/react-start";
import { listStockMovements } from "#/api/generated/endpoints/inventory/inventory";
import { pageParams } from "#/api/page";
import { movementsSchema } from "#/features/inventory/schemas";

export const listMovementsFn = createServerFn({ method: "GET" })
	.validator(movementsSchema)
	.handler(({ data: { productId, page } }) => listStockMovements(productId, pageParams(page)));
