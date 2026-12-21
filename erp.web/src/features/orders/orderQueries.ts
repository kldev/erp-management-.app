import { keepPreviousData, queryOptions } from "@tanstack/react-query";
import { listOrdersFn } from "#/features/orders/orders.functions";
import type { OrderFilters } from "#/features/orders/schemas";

const ORDERS_KEY = ["orders"];

export function ordersQuery(filters: OrderFilters) {
	return queryOptions({
		queryKey: [...ORDERS_KEY, "list", filters],
		queryFn: () => listOrdersFn({ data: filters }),
		// The rows stay in place until the next ones come.
		placeholderData: keepPreviousData,
		// The browser does not ask again for what has just come with the page.
		staleTime: 5_000,
	});
}
