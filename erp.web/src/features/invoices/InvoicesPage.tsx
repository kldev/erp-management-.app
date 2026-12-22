import { useQuery } from "@tanstack/react-query";
import { DataState } from "#/components/DataState";
import { FilterSelect } from "#/components/FilterSelect";
import { Page } from "#/components/Page";
import { Paging } from "#/components/Paging";
import { SearchField } from "#/components/SearchField";
import { Button } from "#/components/ui/button";
import { CustomerFilter } from "#/features/customers/CustomerFilter";
import { DeletedNotice } from "#/features/invoices/DeletedNotice";
import { InvoiceRows } from "#/features/invoices/InvoiceRows";
import { invoicesQuery } from "#/features/invoices/invoiceQueries";
import { type InvoiceFilters, SEARCH_LENGTH } from "#/features/invoices/schemas";
import { INVOICE_STATE_NAMES } from "#/texts/invoices";

type Props = {
	filters: InvoiceFilters;
	/** Changes some filters and goes to the first page, unless the change names another one. */
	onFilter: (change: InvoiceFilters, options?: { replace: boolean }) => void;
};

const NO_FILTERS = { search: undefined, status: undefined, customerId: undefined };

export function InvoicesPage({ filters, onFilter }: Props) {
	const invoices = useQuery(invoicesQuery(filters));
	const filtered = Object.values(filters).some((value) => value !== undefined);
	return (
		<Page title="Invoices" narrow>
			<DeletedNotice />
			<search className="flex flex-wrap items-center gap-x-4 gap-y-3">
				<SearchField
					label="Number, order or customer"
					value={filters.search}
					maxLength={SEARCH_LENGTH}
					// One step of the Back button leaves the list, not a letter of the text.
					onSearch={(search) => onFilter({ search }, { replace: true })}
				/>
				<FilterSelect
					label="Status"
					value={filters.status}
					names={INVOICE_STATE_NAMES}
					onChange={(status) => onFilter({ status })}
				/>
			</search>
			{filters.customerId && (
				<CustomerFilter
					what="invoices"
					id={filters.customerId}
					onClear={() => onFilter({ customerId: undefined })}
				/>
			)}
			<div
				aria-busy={invoices.isPlaceholderData}
				className={invoices.isPlaceholderData ? "opacity-60" : undefined}
			>
				<DataState
					query={invoices}
					isEmpty={({ items }) => items.length === 0}
					empty={
						filtered ? (
							<div className="flex flex-wrap items-center gap-x-4 gap-y-3">
								<p>No invoices match these filters.</p>
								<Button variant="outline" onClick={() => onFilter(NO_FILTERS)}>
									Clear filters
								</Button>
							</div>
						) : (
							"There are no invoices yet."
						)
					}
				>
					{({ items, hasMore }) => (
						<>
							<InvoiceRows invoices={items} />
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
