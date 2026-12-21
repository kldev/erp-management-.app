import { useQuery } from "@tanstack/react-query";
import { Link } from "@tanstack/react-router";
import { useState } from "react";
import type { CustomerResponse } from "#/api/generated/models";
import { ActiveMark } from "#/components/ActiveMark";
import { DataState } from "#/components/DataState";
import { FilterSelect } from "#/components/FilterSelect";
import { Page } from "#/components/Page";
import { Paging } from "#/components/Paging";
import { SearchField } from "#/components/SearchField";
import { SuccessAlert } from "#/components/SuccessAlert";
import { Table } from "#/components/Table";
import { TaxNumberText } from "#/components/TaxNumberText";
import { Button } from "#/components/ui/button";
import { useCan } from "#/features/auth/authQueries";
import { customersQuery } from "#/features/customers/customerQueries";
import { type NewCustomer, NewCustomerDialog } from "#/features/customers/NewCustomerDialog";
import { type CustomerFilters, SEARCH_LENGTH } from "#/features/customers/schemas";
import { ACTIVE_NAMES } from "#/texts/active";
import { COUNTRY_NAMES } from "#/texts/countries";
import { CUSTOMER_KIND_NAMES } from "#/texts/customers";

type Props = {
	filters: CustomerFilters;
	/** Changes some filters and goes to the first page, unless the change names another one. */
	onFilter: (change: CustomerFilters, options?: { replace: boolean }) => void;
};

const NO_FILTERS = { search: undefined, kind: undefined, status: undefined };

export function CustomersPage({ filters, onFilter }: Props) {
	const customers = useQuery(customersQuery(filters));
	const canManage = useCan("customers.manage");
	const [created, setCreated] = useState<NewCustomer>();
	const filtered = Object.values(filters).some((value) => value !== undefined);
	return (
		<Page
			title="Customers"
			narrow
			actions={
				canManage && (
					<NewCustomerDialog onOpen={() => setCreated(undefined)} onCreated={setCreated} />
				)
			}
		>
			{created && (
				<SuccessAlert>
					The customer <CustomerLink id={created.id}>{created.name}</CustomerLink> has been created.
				</SuccessAlert>
			)}
			<search className="flex flex-wrap items-center gap-x-4 gap-y-3">
				<SearchField
					label="Name, e-mail or tax number"
					value={filters.search}
					maxLength={SEARCH_LENGTH}
					// One step of the Back button leaves the list, not a letter of the text.
					onSearch={(search) => onFilter({ search }, { replace: true })}
				/>
				<FilterSelect
					label="Kind"
					value={filters.kind}
					names={CUSTOMER_KIND_NAMES}
					onChange={(kind) => onFilter({ kind })}
				/>
				<FilterSelect
					label="Status"
					value={filters.status}
					names={ACTIVE_NAMES}
					onChange={(status) => onFilter({ status })}
				/>
			</search>
			<div
				aria-busy={customers.isPlaceholderData}
				className={customers.isPlaceholderData ? "opacity-60" : undefined}
			>
				<DataState
					query={customers}
					isEmpty={({ items }) => items.length === 0}
					empty={
						filtered ? (
							<div className="flex flex-wrap items-center gap-x-4 gap-y-3">
								<p>No customers match these filters.</p>
								<Button variant="outline" onClick={() => onFilter(NO_FILTERS)}>
									Clear filters
								</Button>
							</div>
						) : (
							"There are no customers yet."
						)
					}
				>
					{({ items, hasMore }) => (
						<>
							<CustomerTable customers={items} />
							<CustomerCards customers={items} />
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

/** Next to the menu there is no room for all columns. */
const FROM_LARGE = "max-lg:hidden";

const COLUMNS = [
	"Name",
	{ name: "Kind", className: FROM_LARGE },
	"Tax number",
	"City",
	{ name: "Country", className: FROM_LARGE },
	"Status",
];

function CustomerTable({ customers }: { customers: CustomerResponse[] }) {
	return (
		<Table label="Customers" head={COLUMNS}>
			{customers.map(({ id, kind, name, taxNumber, address, active }) => (
				<tr key={id}>
					<td className="w-full max-w-0 truncate" title={name}>
						<CustomerLink id={id}>{name}</CustomerLink>
					</td>
					<td className={FROM_LARGE}>{CUSTOMER_KIND_NAMES[kind]}</td>
					<td>
						<TaxNumberText value={taxNumber} />
					</td>
					<td className="max-w-40 truncate" title={address.city}>
						{address.city}
					</td>
					<td className={`max-w-40 truncate ${FROM_LARGE}`} title={COUNTRY_NAMES[address.country]}>
						{COUNTRY_NAMES[address.country]}
					</td>
					<td>
						<ActiveMark active={active} />
					</td>
				</tr>
			))}
		</Table>
	);
}

function CustomerCards({ customers }: { customers: CustomerResponse[] }) {
	return (
		<ul aria-label="Customers" className="border-t border-line md:hidden">
			{customers.map(({ id, kind, name, taxNumber, address, active }) => (
				<li key={id} className="grid gap-0.5 border-b py-2.5">
					<div className="flex items-start justify-between gap-3">
						<CustomerLink id={id}>{name}</CustomerLink>
						<ActiveMark active={active} />
					</div>
					<div className="flex items-start justify-between gap-3">
						<span className="text-muted-foreground">{CUSTOMER_KIND_NAMES[kind]}</span>
						{taxNumber && <TaxNumberText value={taxNumber} />}
					</div>
					<span className="wrap-anywhere">
						{address.city}, {COUNTRY_NAMES[address.country]}
					</span>
				</li>
			))}
		</ul>
	);
}

function CustomerLink({ id, children }: { id: string; children: string }) {
	return (
		<Link
			to="/customers/$customerId"
			params={{ customerId: id }}
			className="font-semibold wrap-anywhere text-primary hover:underline"
		>
			{children}
		</Link>
	);
}
