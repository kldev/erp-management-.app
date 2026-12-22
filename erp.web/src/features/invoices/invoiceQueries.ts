import { keepPreviousData, queryOptions, useMutation, useQueryClient } from "@tanstack/react-query";
import { ApiError } from "#/api/ApiError";
import type {
	AddEvidenceRequest,
	ChangeInvoiceRequest,
	CreateInvoiceRequest,
	CreateOrderInvoiceRequest,
	Currency,
	InvoiceResponse,
} from "#/api/generated/models";
import {
	addEvidenceFn,
	changeDueDateFn,
	changeInvoiceFn,
	createInvoiceFn,
	createOrderInvoiceFn,
	deleteInvoiceFn,
	getInvoiceFn,
	listInvoicesFn,
	listLatestInvoicesFn,
	moveInvoiceFn,
	previewInvoiceFn,
	removeEvidenceFn,
} from "#/features/invoices/invoices.functions";
import type { InvoiceFilters, InvoiceMove } from "#/features/invoices/schemas";
import type { CompleteLine } from "#/features/invoices/typedInvoice";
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

export function latestInvoicesQuery(customerId: string) {
	return queryOptions({
		queryKey: [...INVOICES_KEY, "latest", customerId],
		queryFn: () => listLatestInvoicesFn({ data: customerId }),
		staleTime: 5_000,
	});
}

export function invoiceQuery(id: string) {
	return queryOptions({
		queryKey: [...INVOICES_KEY, "one", id],
		queryFn: () => getInvoiceFn({ data: id }),
		staleTime: 5_000,
		// VIES is asked in the background, so the page waits for the answer together with the person.
		refetchInterval: ({ state }) => (state.data && isWaitingForVies(state.data) ? 5_000 : false),
	});
}

/** Nobody can send such a draft yet. */
export function isWaitingForVies({ status, vatNumberCheck }: InvoiceResponse) {
	return status === "draft" && vatNumberCheck?.status === "not_checked";
}

/** The page has a result from another day, and the API already needs a new one. */
export function isNotChecked(error: unknown) {
	return error instanceof ApiError && error.code === "invoice.vat_number_not_checked";
}

/** Not among the invoices: nothing saved changes it. The lines come back with their keys. */
export function invoicePreviewQuery(currency: Currency, lines: CompleteLine[]) {
	return queryOptions({
		queryKey: ["invoice-preview", currency, lines],
		queryFn: async () => {
			const counted = await previewInvoiceFn({
				data: { currency, lines: lines.map(({ key, ...line }) => line) },
			});
			return {
				...counted,
				lines: counted.lines.map((line, i) => ({ ...line, key: lines[i]?.key ?? 0 })),
			};
		},
		enabled: lines.length > 0,
		// The amounts stay in place until the next ones come.
		placeholderData: keepPreviousData,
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
		onError: (error) =>
			isNotChecked(error)
				? queryClient.invalidateQueries({ queryKey: invoiceQuery(id).queryKey })
				: undefined,
		// Awaited, so the page already shows the new status when its buttons work again.
		onSuccess: () =>
			Promise.all(CHANGED.map((queryKey) => queryClient.invalidateQueries({ queryKey }))),
	});
}

export function useCreateInvoice() {
	const queryClient = useQueryClient();
	return useMutation({
		mutationFn: (invoice: CreateInvoiceRequest) => createInvoiceFn({ data: invoice }),
		onSuccess: () => {
			// Not awaited: the person goes to the page of the invoice at once.
			queryClient.invalidateQueries({ queryKey: INVOICES_KEY });
		},
	});
}

export function useChangeInvoice(id: string) {
	const queryClient = useQueryClient();
	return useMutation({
		mutationFn: (change: ChangeInvoiceRequest) => changeInvoiceFn({ data: { id, ...change } }),
		// Awaited, so the page of the invoice does not start with the old data.
		onSuccess: () => queryClient.invalidateQueries({ queryKey: INVOICES_KEY }),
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

export function useAddEvidence(id: string) {
	const queryClient = useQueryClient();
	return useMutation({
		mutationFn: (evidence: AddEvidenceRequest) => addEvidenceFn({ data: { id, ...evidence } }),
		onSuccess: () => queryClient.invalidateQueries({ queryKey: INVOICES_KEY }),
	});
}

export function useRemoveEvidence(id: string) {
	const queryClient = useQueryClient();
	return useMutation({
		mutationFn: (removal: { evidenceId: string; version: number }) =>
			removeEvidenceFn({ data: { id, ...removal } }),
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
