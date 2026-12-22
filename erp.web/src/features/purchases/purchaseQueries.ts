import { keepPreviousData, queryOptions, useMutation, useQueryClient } from "@tanstack/react-query";
import {
	type ChangePurchaseRequest,
	type CreatePurchaseRequest,
	Currency,
	type PurchaseLineRequest,
} from "#/api/generated/models";
import { PRODUCTS_KEY } from "#/features/catalog/catalogQueries";
import { MOVEMENTS_KEY } from "#/features/inventory/inventoryQueries";
import {
	changePurchaseFn,
	createPurchaseFn,
	deletePurchaseFn,
	getPurchaseFn,
	listLatestPurchasesFn,
	listPurchasesFn,
	movePurchaseFn,
	previewPurchaseFn,
} from "#/features/purchases/purchases.functions";
import type { PurchaseFilters, PurchaseMove } from "#/features/purchases/schemas";

const PURCHASES_KEY = ["purchases"];

export function purchasesQuery(filters: PurchaseFilters) {
	return queryOptions({
		queryKey: [...PURCHASES_KEY, "list", filters],
		queryFn: () => listPurchasesFn({ data: filters }),
		// The rows stay in place until the next ones come.
		placeholderData: keepPreviousData,
		// The browser does not ask again for what has just come with the page.
		staleTime: 5_000,
	});
}

export function latestPurchasesQuery(supplierId: string) {
	return queryOptions({
		queryKey: [...PURCHASES_KEY, "latest", supplierId],
		queryFn: () => listLatestPurchasesFn({ data: supplierId }),
		staleTime: 5_000,
	});
}

export function purchaseQuery(id: string) {
	return queryOptions({
		queryKey: [...PURCHASES_KEY, "one", id],
		queryFn: () => getPurchaseFn({ data: id }),
		staleTime: 5_000,
	});
}

/** Not among the purchases: nothing saved there changes it. */
export function purchasePreviewQuery(lines: PurchaseLineRequest[]) {
	return queryOptions({
		queryKey: ["purchase-preview", lines],
		queryFn: () => previewPurchaseFn({ data: { currency: Currency.PLN, lines } }),
		enabled: lines.length > 0,
		// The amounts stay in place until the next ones come.
		placeholderData: keepPreviousData,
		staleTime: 5_000,
	});
}

export function useCreatePurchase() {
	const queryClient = useQueryClient();
	return useMutation({
		mutationFn: (data: { key: string; purchase: CreatePurchaseRequest }) =>
			createPurchaseFn({ data }),
		onSuccess: () => {
			// Not awaited: the person goes to the page of the purchase at once.
			queryClient.invalidateQueries({ queryKey: PURCHASES_KEY });
		},
	});
}

export function useChangePurchase(id: string) {
	const queryClient = useQueryClient();
	return useMutation({
		mutationFn: (change: ChangePurchaseRequest) => changePurchaseFn({ data: { id, change } }),
		// Awaited, so the page of the purchase does not start with the old data.
		onSuccess: () => queryClient.invalidateQueries({ queryKey: PURCHASES_KEY }),
	});
}

export function useMovePurchase(id: string) {
	const queryClient = useQueryClient();
	return useMutation({
		mutationFn: (change: { move: PurchaseMove; version: number }) =>
			movePurchaseFn({ data: { id, ...change } }),
		// Awaited, so the page already shows the new status when its buttons work again.
		onSuccess: (_, { move }) =>
			Promise.all(
				// Received goods are in stock.
				(move === "receive" ? [PURCHASES_KEY, PRODUCTS_KEY, MOVEMENTS_KEY] : [PURCHASES_KEY]).map(
					(queryKey) => queryClient.invalidateQueries({ queryKey }),
				),
			),
	});
}

/** Kept in memory, so the message on the list is gone after a reload. */
export const DELETED_PURCHASE_KEY = ["deleted-purchase"];

/** Leaves the page of the purchase before anything asks for the purchase that is gone. */
export function useDeletePurchase(id: string, number: string, onDeleted: () => Promise<void>) {
	const queryClient = useQueryClient();
	return useMutation({
		mutationFn: (version: number) => deletePurchaseFn({ data: { id, version } }),
		onSuccess: async () => {
			queryClient.setQueryData(DELETED_PURCHASE_KEY, number);
			queryClient.invalidateQueries({ queryKey: PURCHASES_KEY, refetchType: "none" });
			await onDeleted();
			queryClient.removeQueries({ queryKey: purchaseQuery(id).queryKey });
		},
	});
}
