import { createServerFn } from "@tanstack/react-start";
import { listPurchases } from "#/api/generated/endpoints/purchases/purchases";
import { pageParams } from "#/api/page";
import { purchaseFiltersSchema } from "#/features/purchases/schemas";

export const listPurchasesFn = createServerFn({ method: "GET" })
	.validator(purchaseFiltersSchema)
	.handler(({ data: { page, ...filters } }) => listPurchases({ ...filters, ...pageParams(page) }));
