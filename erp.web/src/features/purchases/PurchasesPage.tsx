import { useQuery } from "@tanstack/react-query";
import { Link } from "@tanstack/react-router";
import { Plus } from "lucide-react";
import { DataState } from "#/components/DataState";
import { DeletedNotice } from "#/components/DeletedNotice";
import { Page } from "#/components/Page";
import { Paging } from "#/components/Paging";
import { SearchField } from "#/components/SearchField";
import { StatusTabs } from "#/components/StatusTabs";
import { Button, buttonVariants } from "#/components/ui/button";
import { useCan } from "#/features/auth/authQueries";
import { PurchaseRows } from "#/features/purchases/PurchaseRows";
import { DELETED_PURCHASE_KEY, purchasesQuery } from "#/features/purchases/purchaseQueries";
import { type PurchaseFilters, SEARCH_LENGTH } from "#/features/purchases/schemas";
import { SupplierFilter } from "#/features/suppliers/SupplierFilter";
import { PURCHASE_STATUS_NAMES } from "#/texts/purchases";

type Props = {
	filters: PurchaseFilters;
	/** Changes some filters and goes to the first page, unless the change names another one. */
	onFilter: (change: PurchaseFilters, options?: { replace: boolean }) => void;
};

const NO_FILTERS = {
	search: undefined,
	status: undefined,
	supplierId: undefined,
};

export function PurchasesPage({ filters, onFilter }: Props) {
	const purchases = useQuery(purchasesQuery(filters));
	const canManage = useCan("purchases.manage");
	const filtered = Object.values(filters).some((value) => value !== undefined);
	return (
		<Page
			title="Purchases"
			narrow
			actions={
				canManage && (
					<Link to="/purchases/new" className={buttonVariants()}>
						<Plus aria-hidden />
						New purchase
					</Link>
				)
			}
		>
			<DeletedNotice nameKey={DELETED_PURCHASE_KEY}>
				{(number) => <>The draft {number} has been deleted.</>}
			</DeletedNotice>
			<search className="flex flex-wrap items-center gap-x-4 gap-y-3">
				<SearchField
					label="Number or supplier"
					value={filters.search}
					maxLength={SEARCH_LENGTH}
					// One step of the Back button leaves the list, not a letter of the text.
					onSearch={(search) => onFilter({ search }, { replace: true })}
				/>
			</search>
			{filters.supplierId && (
				<SupplierFilter
					id={filters.supplierId}
					onClear={() => onFilter({ supplierId: undefined })}
				/>
			)}
			<StatusTabs label="Purchases by status" value={filters.status} names={PURCHASE_STATUS_NAMES}>
				{(status, tab) => (
					<Link {...tab} to="/purchases" search={{ ...filters, status, page: undefined }} />
				)}
			</StatusTabs>
			<div
				aria-busy={purchases.isPlaceholderData}
				className={purchases.isPlaceholderData ? "opacity-60" : undefined}
			>
				<DataState
					query={purchases}
					isEmpty={({ items }) => items.length === 0}
					empty={
						filtered ? (
							<div className="flex flex-wrap items-center gap-x-4 gap-y-3">
								<p>No purchases match these filters.</p>
								<Button variant="outline" onClick={() => onFilter(NO_FILTERS)}>
									Clear filters
								</Button>
							</div>
						) : (
							"There are no purchases yet."
						)
					}
				>
					{({ items, hasMore }) => (
						<>
							<PurchaseRows purchases={items} />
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
