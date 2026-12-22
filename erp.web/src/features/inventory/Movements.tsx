import { useQuery } from "@tanstack/react-query";
import type { StockMovementResponse } from "#/api/generated/models";
import { ChangeText } from "#/components/ChangeText";
import { DataState } from "#/components/DataState";
import { DateTimeText } from "#/components/DateTimeText";
import { groupThousands } from "#/components/MoneyText";
import { OrderLink } from "#/components/OrderLink";
import { Paging } from "#/components/Paging";
import { Section } from "#/components/Section";
import { Table } from "#/components/Table";
import { Button } from "#/components/ui/button";
import { useCan } from "#/features/auth/authQueries";
import { movementsQuery } from "#/features/inventory/inventoryQueries";
import { PurchaseLink } from "#/features/purchases/PurchaseLink";
import { MOVEMENT_TYPE_NAMES } from "#/texts/inventory";

type Props = {
	productId: string;
	page: number | undefined;
	onPage: (page: number | undefined) => void;
};

export function Movements({ productId, page, onPage }: Props) {
	const movements = useQuery(movementsQuery(productId, page));
	return (
		<Section title="Movements">
			<div
				aria-busy={movements.isPlaceholderData}
				className={movements.isPlaceholderData ? "opacity-60" : undefined}
			>
				<DataState
					query={movements}
					isEmpty={({ items }) => items.length === 0}
					empty={
						page ? (
							<div className="flex flex-wrap items-center gap-x-4 gap-y-3">
								<p>There are no movements on this page.</p>
								<Button variant="outline" onClick={() => onPage(undefined)}>
									First page
								</Button>
							</div>
						) : (
							"The stock of this product has not changed yet."
						)
					}
				>
					{({ items, hasMore }) => (
						<>
							<MovementTable movements={items} />
							<MovementCards movements={items} />
							<Paging page={page} rows={items.length} hasMore={hasMore} onPage={onPage} />
						</>
					)}
				</DataState>
			</div>
		</Section>
	);
}

type RowsProps = { movements: StockMovementResponse[] };

const COLUMNS = [
	"Time",
	"Type",
	{ name: "Change", className: "text-right" },
	{ name: "Stock after", className: "text-right whitespace-nowrap" },
	"Document or reason",
	"Person",
];

function MovementTable({ movements }: RowsProps) {
	return (
		<Table label="Movements" head={COLUMNS}>
			{movements.map((movement) => (
				<tr key={movement.id} className="align-top">
					<td>
						<DateTimeText value={movement.createdAt} />
					</td>
					<td>{MOVEMENT_TYPE_NAMES[movement.type]}</td>
					<td className="text-right">
						<ChangeText change={movement.change} />
					</td>
					<td className="text-right">{groupThousands(String(movement.quantityAfter))}</td>
					<td className="w-full wrap-anywhere">
						<Cause movement={movement} />
					</td>
					<td className="max-w-40 truncate" title={movement.createdByName}>
						{movement.createdByName}
					</td>
				</tr>
			))}
		</Table>
	);
}

function MovementCards({ movements }: RowsProps) {
	return (
		<ul aria-label="Movements" className="border-t border-line md:hidden">
			{movements.map((movement) => (
				<li key={movement.id} className="grid gap-0.5 border-b py-2.5">
					<div className="flex items-start justify-between gap-3">
						<span>{MOVEMENT_TYPE_NAMES[movement.type]}</span>
						<span className="font-semibold">
							<ChangeText change={movement.change} />
						</span>
					</div>
					<div className="flex items-start justify-between gap-3 text-muted-foreground">
						<DateTimeText value={movement.createdAt} />
						<span>Stock after: {groupThousands(String(movement.quantityAfter))}</span>
					</div>
					<p className="wrap-anywhere">
						<Cause movement={movement} />
					</p>
					<p className="wrap-anywhere text-muted-foreground">{movement.createdByName}</p>
				</li>
			))}
		</ul>
	);
}

/** An adjustment has a reason, and every other movement has a document. */
function Cause({ movement: { document, reason } }: { movement: StockMovementResponse }) {
	const canOpenOrders = useCan("orders.read");
	if (!document) {
		return reason;
	}
	if (document.type === "purchase_order") {
		return <PurchaseLink id={document.id} number={document.number} />;
	}
	return canOpenOrders ? (
		<OrderLink id={document.id} number={document.number} />
	) : (
		<span className="whitespace-nowrap">{document.number}</span>
	);
}
