import type { OrderSummaryResponse } from "#/api/generated/models";
import { DateTimeText } from "#/components/DateTimeText";
import { MoneyText } from "#/components/MoneyText";
import { OrderLink } from "#/components/OrderLink";
import { OrderStatusMark } from "#/components/OrderStatusMark";
import { Table } from "#/components/Table";

type Props = {
	orders: OrderSummaryResponse[];
	/** All are of one customer, whose name is already on the page. */
	ofOne?: boolean;
};

/** A table, or cards on a phone. */
export function OrderRows(props: Props) {
	return (
		<>
			<OrderTable {...props} />
			<OrderCards {...props} />
		</>
	);
}

/** Next to the menu there is no room for all columns. */
const FROM_LARGE = "max-lg:hidden";

function OrderTable({ orders, ofOne }: Props) {
	return (
		<Table
			label="Orders"
			head={[
				"Number",
				{ name: "Created", className: ofOne ? "" : FROM_LARGE },
				...(ofOne ? [] : ["Customer"]),
				"Status",
				{ name: "Net total", className: "text-right" },
			]}
		>
			{orders.map(({ id, number, createdAt, customerName, status, netTotal }) => (
				<tr key={id}>
					<td className="whitespace-nowrap">
						<OrderLink id={id} number={number} />
					</td>
					<td className={ofOne ? "w-full" : FROM_LARGE}>
						<DateTimeText value={createdAt} />
					</td>
					{!ofOne && (
						<td className="w-full max-w-0 truncate" title={customerName}>
							{customerName}
						</td>
					)}
					<td>
						<OrderStatusMark status={status} />
					</td>
					<td className="text-right">
						<MoneyText value={netTotal} />
					</td>
				</tr>
			))}
		</Table>
	);
}

function OrderCards({ orders, ofOne }: Props) {
	return (
		<ul aria-label="Orders" className="border-t border-line md:hidden">
			{orders.map(({ id, number, createdAt, customerName, status, netTotal }) => (
				<li key={id} className="grid gap-0.5 border-b py-2.5">
					<div className="flex items-start justify-between gap-3">
						<OrderLink id={id} number={number} />
						<OrderStatusMark status={status} />
					</div>
					{!ofOne && <span className="wrap-anywhere">{customerName}</span>}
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
