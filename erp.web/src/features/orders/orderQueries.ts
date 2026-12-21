import { keepPreviousData, queryOptions, useMutation, useQueryClient } from "@tanstack/react-query";
import { PRODUCTS_KEY } from "#/features/catalog/catalogQueries";
import { MOVEMENTS_KEY } from "#/features/inventory/inventoryQueries";
import { getOrderFn, listOrdersFn, moveOrderFn } from "#/features/orders/orders.functions";
import type { OrderFilters, OrderMove } from "#/features/orders/schemas";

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

export function orderQuery(id: string) {
	return queryOptions({
		queryKey: [...ORDERS_KEY, "one", id],
		queryFn: () => getOrderFn({ data: id }),
		staleTime: 5_000,
	});
}

export function useMoveOrder(id: string) {
	const queryClient = useQueryClient();
	return useMutation({
		mutationFn: (change: { move: OrderMove; version: number }) =>
			moveOrderFn({ data: { id, ...change } }),
		// Awaited, so the page already shows the new status when its buttons work again.
		onSuccess: (_, { move }) =>
			Promise.all(
				// The goods of a cancelled order are back in stock.
				(move === "cancel" ? [ORDERS_KEY, PRODUCTS_KEY, MOVEMENTS_KEY] : [ORDERS_KEY]).map(
					(queryKey) => queryClient.invalidateQueries({ queryKey }),
				),
			),
	});
}
