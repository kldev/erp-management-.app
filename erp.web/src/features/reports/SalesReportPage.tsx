import { useQuery } from "@tanstack/react-query";
import type { ReactNode } from "react";
import type { MoneyBody, MonthSalesResponse, SalesReportResponse } from "#/api/generated/models";
import { placeErrors } from "#/api/placeErrors";
import { DataState } from "#/components/DataState";
import { MONTH_NAMES, partsOf } from "#/components/days";
import { groupThousands, MoneyText } from "#/components/MoneyText";
import { Page } from "#/components/Page";
import { Section } from "#/components/Section";
import { Table } from "#/components/Table";
import { CustomerName } from "#/features/customers/CustomerName";
import { Figures } from "#/features/reports/Figures";
import { PeriodForm } from "#/features/reports/PeriodForm";
import type { Period } from "#/features/reports/period";
import { salesQuery } from "#/features/reports/reportQueries";

const WRONG_PERIOD = "Choose a period of 1 to 366 days, in the years 2000 to 2099.";

type Props = { period: Period; onChoose: (period: Period) => void };

export function SalesReportPage({ period, onChoose }: Props) {
	const report = useQuery(salesQuery(period));
	const refused = placeErrors(report.error, ["from", "to"], {
		texts: { "general.out_of_range": WRONG_PERIOD },
	});
	return (
		<Page title="Sales">
			<p className="max-w-160">
				Sent and paid invoices by the day of issue, in PLN. An invoice in EUR counts at its own
				exchange rate.
			</p>
			<PeriodForm period={period} refused={refused.texts} onChoose={onChoose} />
			{/* A wrong period is explained at its field. */}
			{!(report.error && refused.rest == null) && (
				<div
					aria-busy={report.isPlaceholderData}
					className={report.isPlaceholderData ? "opacity-60" : undefined}
				>
					<DataState query={report}>{(data) => <Report report={data} />}</DataState>
				</div>
			)}
		</Page>
	);
}

function Report({ report }: { report: SalesReportResponse }) {
	const { invoices, net, vat, gross, months, customers, otherCustomers } = report;
	return (
		<div className="grid gap-6">
			<Figures
				items={[
					{ name: "Net", value: <MoneyText value={net} /> },
					{ name: "VAT", value: <MoneyText value={vat} /> },
					{ name: "Gross", value: <MoneyText value={gross} /> },
					{ name: "Invoices", value: groupThousands(String(invoices)) },
				]}
			/>
			{invoices === 0 ? (
				<p>Nothing was sold in this period.</p>
			) : (
				<>
					<Section title="Net sales by month">
						<Months months={months} />
					</Section>
					<div className="grid gap-6 xl:grid-cols-2">
						<Section title="Largest customers">
							<Ranking
								label="Largest customers"
								column="Customer"
								rows={[
									...customers.map(({ id, name, net }) => ({
										key: id,
										name: <CustomerName id={id}>{name}</CustomerName>,
										title: name,
										net,
									})),
									...other("Others", otherCustomers),
								]}
								total={net}
							/>
						</Section>
						<Section title="Largest products">
							<Ranking
								label="Largest products"
								column="Product"
								rows={productRows(report)}
								total={net}
							/>
						</Section>
					</div>
				</>
			)}
		</div>
	);
}

function monthName(day: string) {
	const { year, month } = partsOf(day);
	return `${MONTH_NAMES[month - 1]} ${year}`;
}

/** The bar only helps to compare. The number next to it says the same, so a screen reader skips the bar. */
function Months({ months }: { months: MonthSalesResponse[] }) {
	const largest = Math.max(...months.map(({ net }) => Number(net.amount)));
	const bar = ({ amount }: MoneyBody) => (
		<div aria-hidden className="min-w-0 flex-1">
			<div
				className="h-3 rounded-r-sm bg-primary"
				style={{ width: `${largest > 0 ? (Number(amount) / largest) * 100 : 0}%` }}
			/>
		</div>
	);
	return (
		<div className="max-w-240">
			<Table label="Net sales by month" head={["Month", { name: "Net", className: "text-right" }]}>
				{months.map(({ month, net }) => (
					<tr key={month}>
						<td className="whitespace-nowrap">{monthName(month)}</td>
						<td className="w-full">
							<div className="flex items-center gap-4">
								{bar(net)}
								<span className="min-w-40 text-right">
									<MoneyText value={net} />
								</span>
							</div>
						</td>
					</tr>
				))}
			</Table>
			<ul aria-label="Net sales by month" className="border-t border-line md:hidden">
				{months.map(({ month, net }) => (
					<li key={month} className="grid gap-1 border-b py-2.5">
						<div className="flex flex-wrap justify-between gap-x-3">
							<span>{monthName(month)}</span>
							<MoneyText value={net} />
						</div>
						{Number(net.amount) > 0 && bar(net)}
					</li>
				))}
			</ul>
		</div>
	);
}

type Row = { key: string; name: ReactNode; title?: string; pieces?: number; net: MoneyBody };

/** Left out when there is nothing in it. */
const other = (name: string, net: MoneyBody): Row[] =>
	Number(net.amount) === 0 ? [] : [{ key: name, name, net }];

const productRows = ({ products, otherProducts, services }: SalesReportResponse): Row[] => [
	...products.map(({ sku, name, pieces, net }) => ({
		key: sku,
		name: (
			<>
				{name} <span className="text-muted-foreground">{sku}</span>
			</>
		),
		title: `${name} ${sku}`,
		pieces,
		net,
	})),
	...other("Others", otherProducts),
	...other("Services", services),
];

type RankingProps = { label: string; column: string; rows: Row[]; total: MoneyBody };

function Ranking({ label, column, rows, total }: RankingProps) {
	const withPieces = rows.some(({ pieces }) => pieces !== undefined);
	return (
		<div>
			<Table
				label={label}
				head={[
					column,
					...(withPieces ? [{ name: "Pieces", className: "text-right" }] : []),
					{ name: "Net", className: "text-right" },
				]}
			>
				{rows.map(({ key, name, title, pieces, net }) => (
					<tr key={key}>
						<td className="w-full max-w-0 truncate" title={title}>
							{name}
						</td>
						{withPieces && (
							<td className="text-right whitespace-nowrap">
								{pieces === undefined ? "–" : groupThousands(String(pieces))}
							</td>
						)}
						<td className="text-right">
							<MoneyText value={net} />
						</td>
					</tr>
				))}
				<tr className="font-semibold">
					<td colSpan={withPieces ? 2 : 1}>Total</td>
					<td className="text-right">
						<MoneyText value={total} />
					</td>
				</tr>
			</Table>
			<ul aria-label={label} className="border-t border-line md:hidden">
				{rows.map(({ key, name, pieces, net }) => (
					<li key={key} className="grid gap-0.5 border-b py-2.5">
						<div className="flex flex-wrap justify-between gap-x-3">
							<span className="wrap-anywhere">{name}</span>
							<MoneyText value={net} />
						</div>
						{pieces !== undefined && (
							<span className="text-muted-foreground">
								Pieces: {groupThousands(String(pieces))}
							</span>
						)}
					</li>
				))}
				<li className="flex flex-wrap justify-between gap-x-3 border-b py-2.5 font-semibold">
					<span>Total</span>
					<MoneyText value={total} />
				</li>
			</ul>
		</div>
	);
}
