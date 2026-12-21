import { keepPreviousData, queryOptions } from "@tanstack/react-query";
import { listMovementsFn } from "#/features/inventory/inventory.functions";

const movementsKey = (productId: string) => ["inventory", "movements", productId];

export function movementsQuery(productId: string, page: number | undefined) {
	return queryOptions({
		queryKey: [...movementsKey(productId), page ?? 1],
		queryFn: () => listMovementsFn({ data: { productId, page } }),
		// The rows stay in place until the next ones come.
		placeholderData: keepPreviousData,
		staleTime: 5_000,
	});
}
