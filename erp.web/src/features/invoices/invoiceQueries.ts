import { keepPreviousData, queryOptions, useMutation, useQueryClient } from "@tanstack/react-query";
import type { CreateOrderInvoiceRequest } from "#/api/generated/models";
import {
	changeDueDateFn,
	createOrderInvoiceFn,
	deleteInvoiceFn,
	getInvoiceFn,
	listInvoicesFn,
	moveInvoiceFn,
} from "#/features/invoices/invoices.functions";
import type { InvoiceFilters, InvoiceMove } from "#/features/invoices/schemas";
import { ORDERS_KEY } from "#/features/orders/orderQueries";

const INVOICES_KEY = ["invoices"];

export function invoicesQuery(filters: InvoiceFilters) {
	return queryOptions({
		queryKey: [...INVOICES_KEY, "list", filters],
		queryFn: () => listInvoicesFn({ data: filters }),
		// The rows stay in place until the next ones come.
		placeholderData: keepPreviousData,
		// The browser does not ask again for what has just come with the page.
		staleTime: 5_000,
	});
}

export function invoiceQuery(id: string) {
	return queryOptions({
		queryKey: [...INVOICES_KEY, "one", id],
		queryFn: () => getInvoiceFn({ data: id }),
		staleTime: 5_000,
	});
}

/** An order also shows its invoice. */
const CHANGED = [INVOICES_KEY, ORDERS_KEY];

export function useMoveInvoice(id: string) {
	const queryClient = useQueryClient();
	return useMutation({
		mutationFn: (change: { move: InvoiceMove; version: number }) =>
			moveInvoiceFn({ data: { id, ...change } }),
		// Awaited, so the page already shows the new status when its buttons work again.
		onSuccess: () =>
			Promise.all(CHANGED.map((queryKey) => queryClient.invalidateQueries({ queryKey }))),
	});
}

export function useCreateOrderInvoice() {
	const queryClient = useQueryClient();
	return useMutation({
		mutationFn: (invoice: CreateOrderInvoiceRequest) => createOrderInvoiceFn({ data: invoice }),
		onSuccess: () => {
			// Not awaited: the person goes to the page of the invoice at once.
			for (const queryKey of CHANGED) {
				queryClient.invalidateQueries({ queryKey });
			}
		},
	});
}

/** The order does not show the date. */
export function useChangeDueDate(id: string) {
	const queryClient = useQueryClient();
	return useMutation({
		mutationFn: (change: { dueDate: string; version: number }) =>
			changeDueDateFn({ data: { id, ...change } }),
		onSuccess: () => queryClient.invalidateQueries({ queryKey: INVOICES_KEY }),
	});
}

/** Kept in memory, so the message on the list is gone after a reload. */
export const DELETED_INVOICE_KEY = ["deleted-invoice"];

/** Leaves the page of the invoice before anything asks for the invoice that is gone. */
export function useDeleteInvoice(id: string, buyerName: string, onDeleted: () => Promise<void>) {
	const queryClient = useQueryClient();
	return useMutation({
		mutationFn: (version: number) => deleteInvoiceFn({ data: { id, version } }),
		onSuccess: async () => {
			queryClient.setQueryData(DELETED_INVOICE_KEY, buyerName);
			for (const queryKey of CHANGED) {
				queryClient.invalidateQueries({ queryKey, refetchType: "none" });
			}
			await onDeleted();
			queryClient.removeQueries({ queryKey: invoiceQuery(id).queryKey });
		},
	});
}
