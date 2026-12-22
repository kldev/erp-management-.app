import { createServerFn } from "@tanstack/react-start";
import { listInvoices } from "#/api/generated/endpoints/invoices/invoices";
import { pageParams } from "#/api/page";
import { invoiceFiltersSchema } from "#/features/invoices/schemas";

export const listInvoicesFn = createServerFn({ method: "GET" })
	.validator(invoiceFiltersSchema)
	.handler(({ data: { page, status, ...filters } }) =>
		listInvoices({
			...filters,
			// For the API it is a separate condition, not a status.
			...(status === "overdue" ? { overdue: true } : { status }),
			...pageParams(page),
		}),
	);
