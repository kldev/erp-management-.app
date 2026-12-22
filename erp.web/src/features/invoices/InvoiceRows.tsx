import type { InvoiceSummaryResponse } from "#/api/generated/models";
import { DateText } from "#/components/DateText";
import { InvoiceLink } from "#/components/InvoiceLink";
import { InvoiceStatusMark } from "#/components/InvoiceStatusMark";
import { MoneyText } from "#/components/MoneyText";
import { Table } from "#/components/Table";

type Props = { invoices: InvoiceSummaryResponse[] };

/** A table, or cards on a phone. */
export function InvoiceRows(props: Props) {
	return (
		<>
			<InvoiceTable {...props} />
			<InvoiceCards {...props} />
		</>
	);
}

/** Next to the menu there is no room for all columns. */
const FROM_LARGE = "max-lg:hidden";
const FROM_EXTRA_LARGE = "max-xl:hidden";

function InvoiceTable({ invoices }: Props) {
	return (
		<Table
			label="Invoices"
			head={[
				"Number",
				"Customer",
				{ name: "Order", className: FROM_EXTRA_LARGE },
				{ name: "Issued", className: FROM_EXTRA_LARGE },
				{ name: "Due", className: FROM_LARGE },
				"Status",
				{ name: "Gross total", className: "text-right" },
			]}
		>
			{invoices.map((invoice) => (
				<tr key={invoice.id}>
					<td className="whitespace-nowrap">
						<InvoiceLink {...invoice} />
					</td>
					<td className="w-full max-w-0 truncate" title={invoice.buyerName}>
						{invoice.buyerName}
					</td>
					<td className={`${FROM_EXTRA_LARGE} whitespace-nowrap`}>
						{invoice.order?.number ?? "–"}
					</td>
					<td className={FROM_EXTRA_LARGE}>
						{invoice.issueDate ? <DateText value={invoice.issueDate} /> : "–"}
					</td>
					<td className={FROM_LARGE}>
						<DateText value={invoice.dueDate} />
					</td>
					<td>
						<InvoiceStatusMark {...invoice} />
					</td>
					<td className="text-right">
						<MoneyText value={invoice.grossTotal} />
					</td>
				</tr>
			))}
		</Table>
	);
}

function InvoiceCards({ invoices }: Props) {
	return (
		<ul aria-label="Invoices" className="border-t border-line md:hidden">
			{invoices.map((invoice) => (
				<li key={invoice.id} className="grid gap-0.5 border-b py-2.5">
					<div className="flex items-start justify-between gap-3">
						<InvoiceLink {...invoice} />
						<InvoiceStatusMark {...invoice} />
					</div>
					<span className="wrap-anywhere">{invoice.buyerName}</span>
					<div className="flex flex-wrap items-start justify-between gap-x-3">
						<span className="text-muted-foreground">
							Due <DateText value={invoice.dueDate} />
						</span>
						<MoneyText value={invoice.grossTotal} />
					</div>
				</li>
			))}
		</ul>
	);
}
