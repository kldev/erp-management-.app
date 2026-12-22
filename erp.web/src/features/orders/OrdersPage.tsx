import { useQuery } from "@tanstack/react-query";
import { Link } from "@tanstack/react-router";
import { Plus } from "lucide-react";
import { DataState } from "#/components/DataState";
import { FilterSelect } from "#/components/FilterSelect";
import { Page } from "#/components/Page";
import { Paging } from "#/components/Paging";
import { SearchField } from "#/components/SearchField";
import { StatusTabs } from "#/components/StatusTabs";
import { Button, buttonVariants } from "#/components/ui/button";
import { useCan } from "#/features/auth/authQueries";
import { CustomerFilter } from "#/features/customers/CustomerFilter";
import { OrderRows } from "#/features/orders/OrderRows";
import { ordersQuery } from "#/features/orders/orderQueries";
import { type OrderFilters, SEARCH_LENGTH } from "#/features/orders/schemas";
import { ORDER_STATUS_NAMES } from "#/texts/orders";

type Props = {
	filters: OrderFilters;
	/** Changes some filters and goes to the first page, unless the change names another one. */
	onFilter: (change: OrderFilters, options?: { replace: boolean }) => void;
};

const NO_FILTERS = {
	search: undefined,
	status: undefined,
	customerId: undefined,
	invoiced: undefined,
};

/** A cancelled order needs no invoice, so it is not among those without one. */
const INVOICED_NAMES = { no: "Not invoiced", yes: "Invoiced" };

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
					label="Invoice"
					value={filters.invoiced === undefined ? undefined : filters.invoiced ? "yes" : "no"}
					names={INVOICED_NAMES}
					onChange={(choice) => onFilter({ invoiced: choice && choice === "yes" })}
				/>
			</search>
			{filters.customerId && (
				<CustomerFilter
					what="orders"
					id={filters.customerId}
					onClear={() => onFilter({ customerId: undefined })}
				/>
			)}
			<StatusTabs label="Orders by status" value={filters.status} names={ORDER_STATUS_NAMES}>
				{(status, tab) => (
					<Link {...tab} to="/orders" search={{ ...filters, status, page: undefined }} />
				)}
			</StatusTabs>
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
							<OrderRows orders={items} />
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
