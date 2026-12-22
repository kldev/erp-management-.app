import { createServerFn } from "@tanstack/react-start";
import {
	cancelInvoice,
	changeInvoiceDueDate,
	createOrderInvoice,
	deleteInvoice,
	getInvoice,
	listInvoices,
	payInvoice,
	sendInvoice,
} from "#/api/generated/endpoints/invoices/invoices";
import { pageParams } from "#/api/page";
import {
	createOrderInvoiceSchema,
	dueDateChangeSchema,
	invoiceDeleteSchema,
	invoiceFiltersSchema,
	invoiceIdSchema,
	invoiceMoveSchema,
} from "#/features/invoices/schemas";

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

export const getInvoiceFn = createServerFn({ method: "GET" })
	.validator(invoiceIdSchema)
	.handler(({ data: id }) => getInvoice(id));

/** Only sending answers with a number and a total. */
export const moveInvoiceFn = createServerFn({ method: "POST" })
	.validator(invoiceMoveSchema)
	.handler(async ({ data: { id, move, version } }) => {
		if (move === "send") {
			return { sent: await sendInvoice(id, { version }) };
		}
		await (move === "pay" ? payInvoice : cancelInvoice)(id, { version });
		return { sent: null };
	});

export const createOrderInvoiceFn = createServerFn({ method: "POST" })
	.validator(createOrderInvoiceSchema)
	.handler(({ data }) => createOrderInvoice(data));

export const changeDueDateFn = createServerFn({ method: "POST" })
	.validator(dueDateChangeSchema)
	.handler(({ data: { id, ...change } }) => changeInvoiceDueDate(id, change));

export const deleteInvoiceFn = createServerFn({ method: "POST" })
	.validator(invoiceDeleteSchema)
	.handler(async ({ data: { id, version } }) => {
		await deleteInvoice(id, { version });
	});
