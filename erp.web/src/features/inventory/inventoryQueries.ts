import { keepPreviousData, queryOptions, useMutation, useQueryClient } from "@tanstack/react-query";
import type { AdjustStockRequest } from "#/api/generated/models";
import { PRODUCTS_KEY } from "#/features/catalog/catalogQueries";
import { adjustStockFn, listMovementsFn } from "#/features/inventory/inventory.functions";

export const MOVEMENTS_KEY = ["inventory", "movements"];

const movementsKey = (productId: string) => [...MOVEMENTS_KEY, productId];

export function movementsQuery(productId: string, page: number | undefined) {
	return queryOptions({
		queryKey: [...movementsKey(productId), page ?? 1],
		queryFn: () => listMovementsFn({ data: { productId, page } }),
		// The rows stay in place until the next ones come.
		placeholderData: keepPreviousData,
		staleTime: 5_000,
	});
}

export function useAdjustStock(productId: string) {
	const queryClient = useQueryClient();
	return useMutation({
		mutationFn: (body: AdjustStockRequest) => adjustStockFn({ data: { productId, body } }),
		// Also after an error: the stock is not what the person saw, or the answer has been lost on the way.
		onSettled: () =>
			Promise.all([
				queryClient.invalidateQueries({ queryKey: PRODUCTS_KEY }),
				queryClient.invalidateQueries({ queryKey: movementsKey(productId) }),
			]),
	});
}
