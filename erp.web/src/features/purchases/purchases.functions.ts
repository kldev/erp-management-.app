import { createServerFn } from "@tanstack/react-start";
import { z } from "zod";
import {
	approvePurchase,
	cancelPurchase,
	changePurchase,
	createPurchase,
	deletePurchase,
	getPurchase,
	listPurchases,
	previewPurchase,
	receivePurchase,
	submitPurchase,
} from "#/api/generated/endpoints/purchases/purchases";
import { pageParams } from "#/api/page";
import {
	changePurchaseSchema,
	createPurchaseSchema,
	purchaseDeleteSchema,
	purchaseFiltersSchema,
	purchaseIdSchema,
	purchaseMoveSchema,
	purchasePreviewSchema,
} from "#/features/purchases/schemas";

export const listPurchasesFn = createServerFn({ method: "GET" })
	.validator(purchaseFiltersSchema)
	.handler(({ data: { page, ...filters } }) => listPurchases({ ...filters, ...pageParams(page) }));

/** A few newest ones, for the page of the supplier. */
export const listLatestPurchasesFn = createServerFn({ method: "GET" })
	.validator(z.guid())
	.handler(({ data: supplierId }) => listPurchases({ supplierId, size: 5 }));

export const getPurchaseFn = createServerFn({ method: "GET" })
	.validator(purchaseIdSchema)
	.handler(({ data: id }) => getPurchase(id));

/** Saves nothing. It is a POST only because the lines would not fit in an address. */
export const previewPurchaseFn = createServerFn({ method: "POST" })
	.validator(purchasePreviewSchema)
	.handler(({ data }) => previewPurchase(data));

export const createPurchaseFn = createServerFn({ method: "POST" })
	.validator(createPurchaseSchema)
	.handler(({ data: { key, purchase } }) =>
		createPurchase(purchase, { headers: { "Idempotency-Key": key } }),
	);

export const changePurchaseFn = createServerFn({ method: "POST" })
	.validator(changePurchaseSchema)
	.handler(({ data: { id, change } }) => changePurchase(id, change));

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
