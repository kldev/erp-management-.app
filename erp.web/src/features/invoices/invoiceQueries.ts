import { keepPreviousData, queryOptions } from "@tanstack/react-query";
import { listInvoicesFn } from "#/features/invoices/invoices.functions";
import type { InvoiceFilters } from "#/features/invoices/schemas";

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
