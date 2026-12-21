import { createServerFn } from "@tanstack/react-start";
import { z } from "zod";
import { adjustStock, listStockMovements } from "#/api/generated/endpoints/inventory/inventory";
import { pageParams } from "#/api/page";
import { catalogIdSchema } from "#/features/catalog/schemas";
import { adjustmentSchema, movementsSchema } from "#/features/inventory/schemas";

export const listMovementsFn = createServerFn({ method: "GET" })
	.validator(movementsSchema)
	.handler(({ data: { productId, page } }) => listStockMovements(productId, pageParams(page)));

export const adjustStockFn = createServerFn({ method: "POST" })
	.validator(z.object({ productId: catalogIdSchema, body: adjustmentSchema }))
	.handler(({ data: { productId, body } }) => adjustStock(productId, body));
