import { createServerFn } from "@tanstack/react-start";
import { z } from "zod";
import {
	addInvoiceEvidence,
	cancelInvoice,
	changeInvoice,
	changeInvoiceDueDate,
	createInvoice,
	createOrderInvoice,
	deleteInvoice,
	getInvoice,
	listInvoices,
	payInvoice,
	previewInvoice,
	removeInvoiceEvidence,
	sendInvoice,
} from "#/api/generated/endpoints/invoices/invoices";
import { pageParams } from "#/api/page";
import {
	changeInvoiceSchema,
	createInvoiceSchema,
	createOrderInvoiceSchema,
	dueDateChangeSchema,
	evidenceRemovalSchema,
	evidenceSchema,
	invoiceDeleteSchema,
	invoiceFiltersSchema,
	invoiceIdSchema,
	invoiceMoveSchema,
	invoicePreviewSchema,
} from "#/features/invoices/schemas";

export const listInvoicesFn = createServerFn({ method: "GET" })
	.validator(invoiceFiltersSchema)
	.handler(({ data: { page, status, ...filters } }) =>
		listInvoices({
			...filters,
			// For the API these two are separate conditions, not statuses.
			...(status === "overdue"
				? { overdue: true }
				: status === "no_evidence"
					? { evidenceMissing: true }
					: { status }),
			...pageParams(page),
		}),
	);

/** A few newest ones, for the page of the customer. */
export const listLatestInvoicesFn = createServerFn({ method: "GET" })
	.validator(z.guid())
	.handler(({ data: customerId }) => listInvoices({ customerId, size: 5 }));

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

/** Saves nothing. It is a POST only because the lines would not fit in an address. */
export const previewInvoiceFn = createServerFn({ method: "POST" })
	.validator(invoicePreviewSchema)
	.handler(({ data }) => previewInvoice(data));

export const createInvoiceFn = createServerFn({ method: "POST" })
	.validator(createInvoiceSchema)
	.handler(({ data }) => createInvoice(data));

export const changeInvoiceFn = createServerFn({ method: "POST" })
	.validator(changeInvoiceSchema)
	.handler(({ data: { id, ...change } }) => changeInvoice(id, change));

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

export const addEvidenceFn = createServerFn({ method: "POST" })
	.validator(evidenceSchema)
	.handler(({ data: { id, ...evidence } }) => addInvoiceEvidence(id, evidence));

export const removeEvidenceFn = createServerFn({ method: "POST" })
	.validator(evidenceRemovalSchema)
	.handler(({ data: { id, evidenceId, version } }) =>
		removeInvoiceEvidence(id, evidenceId, { version }),
	);
