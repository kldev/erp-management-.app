import { useQuery } from "@tanstack/react-query";
import { ApiError } from "#/api/ApiError";
import type { InvoiceResponse } from "#/api/generated/models";
import { AddressText } from "#/components/AddressText";
import { DataState } from "#/components/DataState";
import { DateText } from "#/components/DateText";
import { DateTimeText } from "#/components/DateTimeText";
import { DetailRow } from "#/components/DetailRow";
import { ExchangeRateText } from "#/components/ExchangeRateText";
import { InvoiceStatusMark } from "#/components/InvoiceStatusMark";
import { NotFoundPage } from "#/components/NotFoundPage";
import { OrderLink } from "#/components/OrderLink";
import { Page } from "#/components/Page";
import { Section } from "#/components/Section";
import { TaxNumberText } from "#/components/TaxNumberText";
import { VatNumberMark } from "#/components/VatNumberMark";
import { useCan } from "#/features/auth/authQueries";
import { CustomerName } from "#/features/customers/CustomerName";
import { ExportEvidence } from "#/features/invoices/ExportEvidence";
import { InvoiceActions } from "#/features/invoices/InvoiceActions";
import { InvoiceLines } from "#/features/invoices/InvoiceLines";
import { InvoiceTotals } from "#/features/invoices/InvoiceTotals";
import { invoiceQuery } from "#/features/invoices/invoiceQueries";
import { COUNTRY_NAMES } from "#/texts/countries";

/** On a wide screen longer rows would only be harder to read. */
const COLUMNS = "grid items-start gap-8 lg:grid-cols-[minmax(0,1fr)_21rem]";

export function InvoicePage({ id }: { id: string }) {
	const invoice = useQuery(invoiceQuery(id));
	const canManage = useCan("invoices.manage");
	if (invoice.error instanceof ApiError && invoice.error.status === 404) {
		return <NotFoundPage />;
	}
	return (
		<Page
			title={invoice.data ? (invoice.data.number ?? "Draft invoice") : "Invoice"}
			beside={invoice.data && <InvoiceStatusMark {...invoice.data} />}
		>
			<DataState query={invoice}>
				{(current) => (
					<div className="grid max-w-268 gap-8">
						<div className={canManage ? COLUMNS : undefined}>
							<InvoiceDetails invoice={current} />
							{canManage && (
								<InvoiceActions
									invoice={current}
									loading={invoice.isFetching}
									onRead={async () => (await invoice.refetch()).data}
								/>
							)}
						</div>
						<InvoiceLines lines={current.lines} />
						<InvoiceTotals totals={current.totals} expected={current.expectedTotals} />
						<ExportEvidence
							invoice={current}
							canManage={canManage}
							loading={invoice.isFetching}
							onRead={async () => (await invoice.refetch()).data}
						/>
					</div>
				)}
			</DataState>
		</Page>
	);
}

function InvoiceDetails({ invoice }: { invoice: InvoiceResponse }) {
	const { buyer, order, issueDate, exchangeRate, paidAt, cancelledAt } = invoice;
	const { deliveryCountry, vatNumberCheck } = invoice;
	return (
		<Section title="Details">
			<dl className="grid gap-2">
				<DetailRow name="Customer">
					<CustomerName id={invoice.customerId}>{buyer.name}</CustomerName>
				</DetailRow>
				{buyer.taxNumber && (
					<DetailRow name="Tax number">
						<TaxNumberText value={buyer.taxNumber} />
					</DetailRow>
				)}
				{vatNumberCheck && (
					<DetailRow name="EU VAT number">
						<div className="grid gap-0.5">
							<VatNumberMark value={vatNumberCheck} sent={invoice.status !== "draft"} />
						</div>
					</DetailRow>
				)}
				<DetailRow name="Address">
					<AddressText value={buyer.address} />
				</DetailRow>
				{deliveryCountry !== "PL" && (
					<DetailRow name="Goods go to">{COUNTRY_NAMES[deliveryCountry]}</DetailRow>
				)}
				{order && (
					<DetailRow name="Order">
						<OrderLink {...order} />
					</DetailRow>
				)}
				{issueDate && (
					<DetailRow name="Issued">
						<DateText value={issueDate} />
					</DetailRow>
				)}
				{exchangeRate && (
					<DetailRow name="Exchange rate">
						<ExchangeRateText value={exchangeRate} />
					</DetailRow>
				)}
				<DetailRow name="Due">
					<DateText value={invoice.dueDate} />
				</DetailRow>
				<DetailRow name="Created">
					<DateTimeText value={invoice.createdAt} /> by {invoice.createdByName}
				</DetailRow>
				{paidAt && (
					<DetailRow name="Paid">
						<DateTimeText value={paidAt} />
					</DetailRow>
				)}
				{cancelledAt && (
					<DetailRow name="Cancelled">
						<DateTimeText value={cancelledAt} />
					</DetailRow>
				)}
			</dl>
			{invoice.status === "draft" && (
				<p className="text-muted-foreground">
					A draft shows the current data of the customer. Sending keeps a copy of it.
				</p>
			)}
		</Section>
	);
}
