import { useQuery } from "@tanstack/react-query";
import { cn } from "cn";
import { Fragment } from "react";
import type {
	MoneyBody,
	ReceivableAmountsResponse,
	ReceivableCustomerResponse,
} from "#/api/generated/models";
import { DataState } from "#/components/DataState";
import { DateText } from "#/components/DateText";
import { groupThousands, MoneyText } from "#/components/MoneyText";
import { Page } from "#/components/Page";
import { Section } from "#/components/Section";
import { Table } from "#/components/Table";
import { CustomerName } from "#/features/customers/CustomerName";
import { Figures } from "#/features/reports/Figures";
import { receivablesQuery } from "#/features/reports/reportQueries";

/** From the ones that still have time to those that wait the longest. */
const PERIODS = [
	{ key: "notOverdue", name: "Not overdue" },
	{ key: "upTo30Days", name: "1–30 days" },
	{ key: "upTo60Days", name: "31–60 days" },
	{ key: "upTo90Days", name: "61–90 days" },
	{ key: "longer", name: "Over 90 days" },
] as const satisfies { key: keyof ReceivableAmountsResponse; name: string }[];

export function ReceivablesPage() {
	const report = useQuery(receivablesQuery);
	return (
		<Page title="Receivables">
			<DataState
				query={report}
				isEmpty={({ customers }) => customers.length === 0}
				empty="Nobody has to pay anything now."
			>
				{({ day, amounts, customers }) => (
					<>
						<p className="max-w-160">
							Gross amounts of sent invoices that are not paid yet, in PLN, by the number of days
							after the due date. As of <DateText value={day} />.
						</p>
						<Figures
							items={[
								{ name: "Total", value: <MoneyText value={amounts.total} /> },
								...PERIODS.map(({ key, name }) => ({
									name,
									value: <MoneyText value={amounts[key]} />,
								})),
							]}
						/>
						<Section title="Customers">
							<div>
								{/* Next to the menu so many amounts fit only on a large screen. */}
								<div className="max-lg:hidden">
									<CustomerTable customers={customers} />
								</div>
								<CustomerList customers={customers} />
							</div>
						</Section>
					</>
				)}
			</DataState>
		</Page>
	);
}

type Props = { customers: ReceivableCustomerResponse[] };

function CustomerTable({ customers }: Props) {
	return (
		<Table
			label="Customers"
			head={[
				"Customer",
				...[...PERIODS, { name: "Total" }].map(({ name }) => ({
					name,
					className: "text-right whitespace-nowrap",
				})),
			]}
		>
			{customers.map(({ id, name, amounts }) => (
				<tr key={id}>
					<td className="w-full max-w-0 truncate" title={name}>
						<CustomerName id={id}>{name}</CustomerName>
					</td>
					{PERIODS.map(({ key }) => (
						<AmountCell key={key} value={amounts[key]} />
					))}
					<AmountCell value={amounts.total} className="font-semibold" />
				</tr>
			))}
		</Table>
	);
}

/** Without the currency, which is said above and would take the place of the name. */
function AmountCell({ value: { amount }, className }: { value: MoneyBody; className?: string }) {
	return (
		<td className={cn("text-right whitespace-nowrap", className)}>
			{isZero(amount) ? "–" : groupThousands(amount)}
		</td>
	);
}

const isZero = (amount: string) => Number(amount) === 0;

/** On a phone only the periods in which this customer has something to pay. */
function CustomerList({ customers }: Props) {
	return (
		<ul aria-label="Customers" className="border-t border-line lg:hidden">
			{customers.map(({ id, name, amounts }) => (
				<li key={id} className="grid gap-1 border-b py-2.5">
					<div className="flex flex-wrap items-start justify-between gap-x-3">
						<span className="wrap-anywhere">
							<CustomerName id={id}>{name}</CustomerName>
						</span>
						<span className="font-semibold">
							<MoneyText value={amounts.total} />
						</span>
					</div>
					<div className="grid grid-cols-[1fr_auto] gap-x-3 gap-y-0.5">
						{PERIODS.filter(({ key }) => !isZero(amounts[key].amount)).map(({ key, name }) => (
							<Fragment key={key}>
								<span className="text-muted-foreground">{name}</span>
								<span className="text-right">
									<MoneyText value={amounts[key]} />
								</span>
							</Fragment>
						))}
					</div>
				</li>
			))}
		</ul>
	);
}
