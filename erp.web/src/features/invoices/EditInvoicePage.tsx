import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useNavigate } from "@tanstack/react-router";
import { useState } from "react";
import { ApiError } from "#/api/ApiError";
import type { CustomerResponse, InvoiceResponse } from "#/api/generated/models";
import { DataState } from "#/components/DataState";
import { ErrorAlert } from "#/components/ErrorAlert";
import { NotFoundPage } from "#/components/NotFoundPage";
import { Page } from "#/components/Page";
import { StaleNotice } from "#/components/StaleNotice";
import { buttonVariants } from "#/components/ui/button";
import { customerQuery } from "#/features/customers/customerQueries";
import { InvoiceForm } from "#/features/invoices/InvoiceForm";
import { invoiceQuery, useChangeInvoice } from "#/features/invoices/invoiceQueries";
import { isOutdated } from "#/features/invoices/isOutdated";
import { toTyped } from "#/features/invoices/typedInvoice";

export function EditInvoicePage({ id }: { id: string }) {
	const invoice = useQuery(invoiceQuery(id));
	const customerId = invoice.data?.customerId;
	const customer = useQuery({ ...customerQuery(customerId ?? ""), enabled: !!customerId });
	if (invoice.error instanceof ApiError && invoice.error.status === 404) {
		return <NotFoundPage />;
	}
	return (
		<Page title="Edit draft invoice">
			<DataState query={invoice}>
				{(current) => (
					<DataState query={customer}>
						{(buyer) => <EditInvoice invoice={current} customer={buyer} />}
					</DataState>
				)}
			</DataState>
		</Page>
	);
}

type Opened = { invoice: InvoiceResponse; customer: CustomerResponse };

/**
 * Keeps the invoice from the moment the page opened. Data that comes later from the background does not change it, so a
 * change of somebody else is noticed at saving and nothing typed disappears.
 */
function EditInvoice(props: Opened) {
	const queryClient = useQueryClient();
	const navigate = useNavigate();
	const [{ invoice, customer }, setOpened] = useState<Opened>(props);
	const [loading, setLoading] = useState(false);
	const { id, version } = invoice;
	const change = useChangeInvoice(id);

	if (invoice.status !== "draft" || invoice.order) {
		return (
			<div className="grid justify-items-start gap-3">
				<p>
					{invoice.order
						? "The customer and lines come from the order and cannot change."
						: "This invoice is no longer a draft, so it cannot be edited."}
				</p>
				<BackToInvoice id={id}>Go to the invoice</BackToInvoice>
			</div>
		);
	}

	const load = async () => {
		setLoading(true);
		try {
			const newest = await queryClient.query({ ...invoiceQuery(id), staleTime: 0 });
			const buyer = await queryClient.query(customerQuery(newest.customerId));
			setOpened({ invoice: newest, customer: buyer });
		} catch {
			// The notice stays, with its button. A deleted invoice is not found by the page itself.
		}
		setLoading(false);
	};

	return (
		<InvoiceForm
			// Loaded data replaces everything typed.
			key={version}
			initial={toTyped(invoice, customer)}
			submit="Save"
			discardTitle="Discard your changes?"
			onSave={async (typed) => {
				await change.mutateAsync({ ...typed, version });
				return () => navigate({ to: "/invoices/$invoiceId", params: { invoiceId: id } });
			}}
			explain={(error) =>
				isOutdated(error) ? (
					<StaleNotice typed loading={loading} onLoad={load} />
				) : (
					<ErrorAlert error={error} />
				)
			}
		>
			<BackToInvoice id={id}>Cancel</BackToInvoice>
		</InvoiceForm>
	);
}

function BackToInvoice({ id, children }: { id: string; children: string }) {
	return (
		<Link
			to="/invoices/$invoiceId"
			params={{ invoiceId: id }}
			className={buttonVariants({ variant: "outline" })}
		>
			{children}
		</Link>
	);
}
