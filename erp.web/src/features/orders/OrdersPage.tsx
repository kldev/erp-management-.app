import { useQuery } from "@tanstack/react-query";
import { Link } from "@tanstack/react-router";
import { Plus } from "lucide-react";
import type { OrderSummaryResponse } from "#/api/generated/models";
import { DataState } from "#/components/DataState";
import { DateTimeText } from "#/components/DateTimeText";
import { FilterSelect } from "#/components/FilterSelect";
import { MoneyText } from "#/components/MoneyText";
import { OrderStatusMark } from "#/components/OrderStatusMark";
import { Page } from "#/components/Page";
import { Paging } from "#/components/Paging";
import { SearchField } from "#/components/SearchField";
import { Table } from "#/components/Table";
import { Button, buttonVariants } from "#/components/ui/button";
import { useCan } from "#/features/auth/authQueries";
import { customerQuery } from "#/features/customers/customerQueries";
import { ordersQuery } from "#/features/orders/orderQueries";
import { type OrderFilters, SEARCH_LENGTH } from "#/features/orders/schemas";
import { ORDER_STATUS_NAMES } from "#/texts/orders";

type Props = {
	filters: OrderFilters;
	/** Changes some filters and goes to the first page, unless the change names another one. */
	onFilter: (change: OrderFilters, options?: { replace: boolean }) => void;
};

const NO_FILTERS = { search: undefined, status: undefined, customerId: undefined };

export function OrdersPage({ filters, onFilter }: Props) {
	const orders = useQuery(ordersQuery(filters));
	const filtered = Object.values(filters).some((value) => value !== undefined);
	const canManage = useCan("orders.manage");
	return (
		<Page
			title="Orders"
			narrow
			actions={
				canManage && (
					<Link to="/orders/new" className={buttonVariants()}>
						<Plus aria-hidden />
						New order
					</Link>
				)
			}
		>
			<search className="flex flex-wrap items-center gap-x-4 gap-y-3">
				<SearchField
					label="Number or customer"
					value={filters.search}
					maxLength={SEARCH_LENGTH}
					// One step of the Back button leaves the list, not a letter of the text.
					onSearch={(search) => onFilter({ search }, { replace: true })}
				/>
				<FilterSelect
					label="Status"
					value={filters.status}
					names={ORDER_STATUS_NAMES}
					onChange={(status) => onFilter({ status })}
				/>
			</search>
			{filters.customerId && (
				<CustomerFilter
					id={filters.customerId}
					onClear={() => onFilter({ customerId: undefined })}
				/>
			)}
			<div
				aria-busy={orders.isPlaceholderData}
				className={orders.isPlaceholderData ? "opacity-60" : undefined}
			>
				<DataState
					query={orders}
					isEmpty={({ items }) => items.length === 0}
					empty={
						filtered ? (
							<div className="flex flex-wrap items-center gap-x-4 gap-y-3">
								<p>No orders match these filters.</p>
								<Button variant="outline" onClick={() => onFilter(NO_FILTERS)}>
									Clear filters
								</Button>
							</div>
						) : (
							"There are no orders yet."
						)
					}
				>
					{({ items, hasMore }) => (
						<>
							<OrderTable orders={items} />
							<OrderCards orders={items} />
							<Paging
								page={filters.page}
								rows={items.length}
								hasMore={hasMore}
								onPage={(page) => onFilter({ page })}
							/>
						</>
					)}
				</DataState>
			</div>
		</Page>
	);
}

/** Comes from the page of a customer, so there is no field to choose it here. */
function CustomerFilter({ id, onClear }: { id: string; onClear: () => void }) {
	// The filter works also when the name cannot be read.
	const { data: customer } = useQuery(customerQuery(id));
	return (
		<div className="flex flex-wrap items-center gap-x-4 gap-y-2">
			<p className="min-w-0 wrap-anywhere">
				Only orders of <strong>{customer?.name ?? "one customer"}</strong>
			</p>
			<Button variant="outline" onClick={onClear}>
				Show all customers
			</Button>
		</div>
	);
}

/** Next to the menu there is no room for all columns. */
const FROM_LARGE = "max-lg:hidden";

const COLUMNS = [
	"Number",
	{ name: "Created", className: FROM_LARGE },
	"Customer",
	"Status",
	{ name: "Net total", className: "text-right" },
];

function OrderTable({ orders }: { orders: OrderSummaryResponse[] }) {
	return (
		<Table label="Orders" head={COLUMNS}>
			{orders.map(({ id, number, createdAt, customerName, status, netTotal }) => (
				<tr key={id}>
					<td className="whitespace-nowrap">
						<OrderLink id={id}>{number}</OrderLink>
					</td>
					<td className={FROM_LARGE}>
						<DateTimeText value={createdAt} />
					</td>
					<td className="w-full max-w-0 truncate" title={customerName}>
						{customerName}
					</td>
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

function OrderCards({ orders }: { orders: OrderSummaryResponse[] }) {
	return (
		<ul aria-label="Orders" className="border-t border-line md:hidden">
			{orders.map(({ id, number, createdAt, customerName, status, netTotal }) => (
				<li key={id} className="grid gap-0.5 border-b py-2.5">
					<div className="flex items-start justify-between gap-3">
						<OrderLink id={id}>{number}</OrderLink>
						<OrderStatusMark status={status} />
					</div>
					<span className="wrap-anywhere">{customerName}</span>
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

function OrderLink({ id, children }: { id: string; children: string }) {
	return (
		<Link
			to="/orders/$orderId"
			params={{ orderId: id }}
			className="font-semibold text-primary hover:underline"
		>
			{children}
		</Link>
	);
}
