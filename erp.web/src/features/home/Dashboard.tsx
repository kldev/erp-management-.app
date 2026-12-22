import { useQuery } from "@tanstack/react-query";
import { type LinkOptions, linkOptions } from "@tanstack/react-router";
import type { ReactNode } from "react";
import type { DashboardResponse } from "#/api/generated/models";
import { DataState } from "#/components/DataState";
import { groupThousands, MoneyText } from "#/components/MoneyText";
import { Section } from "#/components/Section";
import { Tile } from "#/features/home/Tile";
import { dashboardQuery } from "#/features/reports/reportQueries";

type TileData = { name: string; link: LinkOptions; value: ReactNode; note?: ReactNode };

/** What waits for this person. Each number leads to the list on which it was counted. */
export function Dashboard() {
	const dashboard = useQuery(dashboardQuery);
	const tiles = dashboard.data && tilesOf(dashboard.data);
	if (tiles?.length === 0) {
		return null;
	}
	return (
		<Section title="Today">
			<DataState query={dashboard}>
				{() => (
					<ul className="grid grid-cols-2 gap-3 lg:grid-cols-3 2xl:grid-cols-5">
						{tiles?.map(({ name, link, value, note }) => (
							<li key={name}>
								<Tile name={name} link={link} value={value} note={note} />
							</li>
						))}
					</ul>
				)}
			</DataState>
		</Section>
	);
}

/** The server leaves out, with a null, what this person may not see. Zero stays: nothing waits is an answer too. */
function tilesOf(data: DashboardResponse): TileData[] {
	const count = (name: string, number: number | null, link: LinkOptions, note?: ReactNode) =>
		number === null
			? []
			: [
					{
						name,
						link,
						value: groupThousands(String(number)),
						note: number === 0 ? "Nothing waits" : note,
					},
				];
	const { overdueInvoices: overdue, salesThisMonth: sales } = data;
	return [
		...count(
			"Orders to ship",
			data.ordersToShip,
			linkOptions({ to: "/orders", search: { status: "pending" } }),
		),
		...count(
			"Products low on stock",
			data.productsLowOnStock,
			linkOptions({ to: "/products", search: { stock: "low" } }),
		),
		...count(
			"Purchases to approve",
			data.purchasesToApprove,
			linkOptions({ to: "/purchases", search: { status: "submitted" } }),
		),
		...count(
			"Purchases to receive",
			data.purchasesToReceive,
			linkOptions({ to: "/purchases", search: { status: "approved" } }),
		),
		...count(
			"Orders without an invoice",
			data.ordersToInvoice,
			linkOptions({ to: "/orders", search: { invoiced: false } }),
		),
		...count(
			"Drafts of invoices",
			data.invoiceDrafts,
			linkOptions({ to: "/invoices", search: { status: "draft" } }),
		),
		...count(
			"Overdue invoices",
			overdue?.count ?? null,
			linkOptions({ to: "/invoices", search: { status: "overdue" } }),
			overdue && (
				<>
					<MoneyText value={overdue.gross} /> gross
				</>
			),
		),
		...count(
			"Invoices without evidence of export",
			data.invoicesWithoutEvidence,
			linkOptions({ to: "/invoices", search: { status: "no_evidence" } }),
		),
		...(sales
			? [
					{
						name: "Sales this month",
						link: linkOptions({ to: "/reports/sales" }),
						value: <MoneyText value={sales} />,
						note: "Net",
					},
				]
			: []),
	];
}
