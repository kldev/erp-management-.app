import { keepPreviousData, queryOptions, useMutation, useQueryClient } from "@tanstack/react-query";
import {
	type CreateOrderRequest,
	Currency,
	type MoneyBody,
	type OrderLineRequest,
} from "#/api/generated/models";
import { PRODUCTS_KEY } from "#/features/catalog/catalogQueries";
import { MOVEMENTS_KEY } from "#/features/inventory/inventoryQueries";
import {
	createOrderFn,
	getOrderFn,
	listLatestOrdersFn,
	listOrdersFn,
	moveOrderFn,
	previewOrderFn,
} from "#/features/orders/orders.functions";
import type { OrderFilters, OrderMove } from "#/features/orders/schemas";

export const ORDERS_KEY = ["orders"];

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

export function latestOrdersQuery(customerId: string) {
	return queryOptions({
		queryKey: [...ORDERS_KEY, "latest", customerId],
		queryFn: () => listLatestOrdersFn({ data: customerId }),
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

/** Not among the orders: it depends on the catalog and the stock. */
export function orderPreviewQuery(lines: OrderLineRequest[]) {
	return queryOptions({
		queryKey: ["order-preview", lines],
		queryFn: () => previewOrderFn({ data: { currency: Currency.PLN, lines } }),
		enabled: lines.length > 0,
		// The amounts stay in place until the next ones come.
		placeholderData: keepPreviousData,
		staleTime: 5_000,
	});
}

/** What the page of a new order says once, right after it was saved. */
export type CreatedOrder = {
	number: string;
	netTotal: MoneyBody;
	/** The total that the person saw and agreed to. */
	expected: MoneyBody;
};

/** Kept in memory, so the message is gone after a reload. */
export const createdOrderKey = (id: string) => ["created-order", id];

export function useCreateOrder() {
	const queryClient = useQueryClient();
	return useMutation({
		mutationFn: ({ key, order }: { key: string; order: CreateOrderRequest; expected: MoneyBody }) =>
			createOrderFn({ data: { key, order } }),
		onSuccess: ({ id, number, netTotal }, { expected }) => {
			const created: CreatedOrder = { number, netTotal, expected };
			queryClient.setQueryData(createdOrderKey(id), created);
			// Not awaited: the person goes to the page of the order at once.
			for (const queryKey of [ORDERS_KEY, PRODUCTS_KEY, MOVEMENTS_KEY]) {
				queryClient.invalidateQueries({ queryKey });
			}
		},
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
