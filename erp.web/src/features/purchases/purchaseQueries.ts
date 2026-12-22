import { keepPreviousData, queryOptions } from "@tanstack/react-query";
import { listPurchasesFn } from "#/features/purchases/purchases.functions";
import type { PurchaseFilters } from "#/features/purchases/schemas";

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
