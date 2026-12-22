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
import { CustomerFilter } from "#/features/customers/CustomerFilter";
import { InvoiceRows } from "#/features/invoices/InvoiceRows";
import { DELETED_INVOICE_KEY, invoicesQuery } from "#/features/invoices/invoiceQueries";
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
	const canManage = useCan("invoices.manage");
	const filtered = Object.values(filters).some((value) => value !== undefined);
	return (
		<Page
			title="Invoices"
			actions={
				canManage && (
					<Link to="/invoices/new" className={buttonVariants()}>
						<Plus aria-hidden />
						New invoice
					</Link>
				)
			}
			narrow
		>
			<DeletedNotice nameKey={DELETED_INVOICE_KEY}>
				{(buyer) => <>The draft for {buyer} has been deleted.</>}
			</DeletedNotice>
			<search className="flex flex-wrap items-center gap-x-4 gap-y-3">
				<SearchField
					label="Number, order or customer"
					value={filters.search}
					maxLength={SEARCH_LENGTH}
					// One step of the Back button leaves the list, not a letter of the text.
					onSearch={(search) => onFilter({ search }, { replace: true })}
				/>
			</search>
			{filters.customerId && (
				<CustomerFilter
					what="invoices"
					id={filters.customerId}
					onClear={() => onFilter({ customerId: undefined })}
				/>
			)}
			<StatusTabs label="Invoices by status" value={filters.status} names={INVOICE_STATE_NAMES}>
				{(status, tab) => (
					<Link {...tab} to="/invoices" search={{ ...filters, status, page: undefined }} />
				)}
			</StatusTabs>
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
