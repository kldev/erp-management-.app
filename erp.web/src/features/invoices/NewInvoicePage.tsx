import { useQuery } from "@tanstack/react-query";
import { Link, useNavigate } from "@tanstack/react-router";
import { useState } from "react";
import { ApiError } from "#/api/ApiError";
import type { CustomerResponse } from "#/api/generated/models";
import { ErrorAlert } from "#/components/ErrorAlert";
import { Page } from "#/components/Page";
import { Skeleton } from "#/components/ui/skeleton";
import { customerQuery } from "#/features/customers/customerQueries";
import { InvoiceForm } from "#/features/invoices/InvoiceForm";
import { useCreateInvoice } from "#/features/invoices/invoiceQueries";
import { newInvoice } from "#/features/invoices/typedInvoice";

/** The customer may come from the address. Without an active one the person chooses. */
export function NewInvoicePage({ customerId }: { customerId: string | undefined }) {
	const customer = useQuery({ ...customerQuery(customerId ?? ""), enabled: !!customerId });
	return (
		<Page title="New invoice">
			{customer.isLoading ? (
				<div role="status" className="grid max-w-268 gap-2">
					<span className="sr-only">Loading</span>
					<Skeleton className="h-8" />
					<Skeleton className="h-8" />
				</div>
			) : (
				<NewInvoiceForm given={customer.data?.active ? customer.data : null} />
			)}
		</Page>
	);
}

function NewInvoiceForm({ given }: { given: CustomerResponse | null }) {
	const navigate = useNavigate();
	const create = useCreateInvoice();
	const [initial] = useState(() => newInvoice(given));
	return (
		<InvoiceForm
			initial={initial}
			submit="Create draft"
			discardTitle="Discard this invoice?"
			onSave={async (invoice) => {
				const { id } = await create.mutateAsync(invoice);
				// The way back leads to the list and not to an empty form.
				return () =>
					navigate({ to: "/invoices/$invoiceId", params: { invoiceId: id }, replace: true });
			}}
			explain={(error) => (
				<ErrorAlert error={error}>
					{!(error instanceof ApiError && error.code) && (
						// Sent again, it would make another draft.
						<p>
							The draft may have been saved. Check the <Link to="/invoices">invoices</Link> before
							you try again.
						</p>
					)}
				</ErrorAlert>
			)}
		/>
	);
}
