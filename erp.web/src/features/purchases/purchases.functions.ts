import { createServerFn } from "@tanstack/react-start";
import {
	approvePurchase,
	cancelPurchase,
	deletePurchase,
	getPurchase,
	listPurchases,
	receivePurchase,
	submitPurchase,
} from "#/api/generated/endpoints/purchases/purchases";
import { pageParams } from "#/api/page";
import {
	purchaseDeleteSchema,
	purchaseFiltersSchema,
	purchaseIdSchema,
	purchaseMoveSchema,
} from "#/features/purchases/schemas";

export const listPurchasesFn = createServerFn({ method: "GET" })
	.validator(purchaseFiltersSchema)
	.handler(({ data: { page, ...filters } }) => listPurchases({ ...filters, ...pageParams(page) }));

export const getPurchaseFn = createServerFn({ method: "GET" })
	.validator(purchaseIdSchema)
	.handler(({ data: id }) => getPurchase(id));

const MOVES = {
	submit: submitPurchase,
	approve: approvePurchase,
	receive: receivePurchase,
	cancel: cancelPurchase,
};

export const movePurchaseFn = createServerFn({ method: "POST" })
	.validator(purchaseMoveSchema)
	.handler(({ data: { id, move, version } }) => MOVES[move](id, { version }));

export const deletePurchaseFn = createServerFn({ method: "POST" })
	.validator(purchaseDeleteSchema)
	.handler(async ({ data: { id, version } }) => {
		await deletePurchase(id, { version });
	});
