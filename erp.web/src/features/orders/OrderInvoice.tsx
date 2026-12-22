import { useNavigate } from "@tanstack/react-router";
import { ReceiptText } from "lucide-react";
import { useEffect, useRef } from "react";
import { ApiError } from "#/api/ApiError";
import type { OrderResponse } from "#/api/generated/models";
import { ErrorAlert } from "#/components/ErrorAlert";
import { FormDialog } from "#/components/FormDialog";
import { InvoiceLink } from "#/components/InvoiceLink";
import { InvoiceStatusMark } from "#/components/InvoiceStatusMark";
import { Section } from "#/components/Section";
import { Button } from "#/components/ui/button";
import { useCan } from "#/features/auth/authQueries";
import { DueDateForm } from "#/features/invoices/DueDateForm";
import { useCreateOrderInvoice } from "#/features/invoices/invoiceQueries";

type Props = { order: OrderResponse; onRead: () => Promise<unknown> };

/** The invoice of the order, or the way to make one. */
export function OrderInvoice({ order, onRead }: Props) {
	const { id, invoice, customerName } = order;
	const canOpen = useCan("invoices.read");
	const canManage = useCan("invoices.manage");
	const navigate = useNavigate();
	const create = useCreateOrderInvoice();
	const outdated = isOutdated(create.error);
	const refusal = useRef<HTMLDivElement>(null);
	// The window has closed because of it, and its button may be gone.
	useEffect(() => {
		if (outdated) {
			refusal.current?.focus();
		}
	}, [outdated]);

	return (
		<Section title="Invoice">
			{outdated && (
				<div ref={refusal} tabIndex={-1}>
					<ErrorAlert error={create.error} />
				</div>
			)}
			{invoice ? (
				<div className="flex flex-wrap items-center gap-x-3.5 gap-y-1">
					{canOpen ? (
						<InvoiceLink id={invoice.id} number={invoice.number} buyerName={customerName} />
					) : (
						(invoice.number ?? "Draft")
					)}
					{/* The link of a draft already says so. */}
					{invoice.number && <InvoiceStatusMark status={invoice.status} overdue={false} />}
				</div>
			) : (
				<p className="text-muted-foreground">Not invoiced yet</p>
			)}
			{!invoice && canManage && order.status !== "cancelled" && (
				<div className="justify-self-start">
					<FormDialog
						trigger={
							<Button variant="outline">
								<ReceiptText aria-hidden />
								Create invoice
							</Button>
						}
						title={`Invoice for ${order.number}`}
						discardTitle="Discard the invoice?"
						onOpen={create.reset}
					>
						{(close) => (
							<DueDateForm
								submit="Create draft"
								error={create.error}
								onSave={async (dueDate) => {
									try {
										const { id: invoiceId } = await create.mutateAsync({ orderId: id, dueDate });
										await navigate({ to: "/invoices/$invoiceId", params: { invoiceId } });
									} catch (error) {
										if (isOutdated(error)) {
											close();
											await onRead();
										}
										throw error;
									}
								}}
							>
								<p>
									The draft takes the lines, prices and discounts of the order. You can check it
									before you send it.
								</p>
							</DueDateForm>
						)}
					</FormDialog>
				</div>
			)}
		</Section>
	);
}

/** No other date would help: the order on this page is old. */
function isOutdated(error: unknown) {
	return (
		error instanceof ApiError &&
		(error.code === "invoice.order_already_invoiced" || error.code === "invoice.order_cancelled")
	);
}
