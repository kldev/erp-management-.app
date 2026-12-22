import type { PurchaseSummaryResponse } from "#/api/generated/models";
import { DateTimeText } from "#/components/DateTimeText";
import { MoneyText } from "#/components/MoneyText";
import { PurchaseStatusMark } from "#/components/PurchaseStatusMark";
import { Table } from "#/components/Table";
import { PurchaseLink } from "#/features/purchases/PurchaseLink";

type Props = {
	purchases: PurchaseSummaryResponse[];
};

/** A table, or cards on a phone. */
export function PurchaseRows(props: Props) {
	return (
		<>
			<PurchaseTable {...props} />
			<PurchaseCards {...props} />
		</>
	);
}

/** Next to the menu there is no room for all columns. */
const FROM_LARGE = "max-lg:hidden";

function PurchaseTable({ purchases }: Props) {
	return (
		<Table
			label="Purchases"
			head={[
				"Number",
				{ name: "Created", className: FROM_LARGE },
				"Supplier",
				"Status",
				{ name: "Net total", className: "text-right" },
			]}
		>
			{purchases.map(({ id, number, createdAt, supplierName, status, netTotal }) => (
				<tr key={id}>
					<td>
						<PurchaseLink id={id} number={number} />
					</td>
					<td className={FROM_LARGE}>
						<DateTimeText value={createdAt} />
					</td>
					<td className="w-full max-w-0 truncate" title={supplierName}>
						{supplierName}
					</td>
					<td>
						<PurchaseStatusMark status={status} />
					</td>
					<td className="text-right">
						<MoneyText value={netTotal} />
					</td>
				</tr>
			))}
		</Table>
	);
}

function PurchaseCards({ purchases }: Props) {
	return (
		<ul aria-label="Purchases" className="border-t border-line md:hidden">
			{purchases.map(({ id, number, createdAt, supplierName, status, netTotal }) => (
				<li key={id} className="grid gap-0.5 border-b py-2.5">
					<div className="flex items-start justify-between gap-3">
						<PurchaseLink id={id} number={number} />
						<PurchaseStatusMark status={status} />
					</div>
					<span className="wrap-anywhere">{supplierName}</span>
					<div className="flex flex-wrap items-start justify-between gap-x-3">
						<span className="text-muted-foreground">
							<DateTimeText value={createdAt} />
						</span>
						<MoneyText value={netTotal} />
					</div>
				</li>
			))}
		</ul>
	);
}
