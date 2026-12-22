import { useQuery } from "@tanstack/react-query";
import { Link } from "@tanstack/react-router";
import { useState } from "react";
import type { SupplierResponse } from "#/api/generated/models";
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
import { type NewSupplier, NewSupplierDialog } from "#/features/suppliers/NewSupplierDialog";
import { SEARCH_LENGTH, type SupplierFilters } from "#/features/suppliers/schemas";
import { suppliersQuery } from "#/features/suppliers/supplierQueries";
import { ACTIVE_NAMES } from "#/texts/active";
import { COUNTRY_NAMES } from "#/texts/countries";

type Props = {
	filters: SupplierFilters;
	/** Changes some filters and goes to the first page, unless the change names another one. */
	onFilter: (change: SupplierFilters, options?: { replace: boolean }) => void;
};

const NO_FILTERS = { search: undefined, status: undefined };

export function SuppliersPage({ filters, onFilter }: Props) {
	const suppliers = useQuery(suppliersQuery(filters));
	const [created, setCreated] = useState<NewSupplier>();
	const filtered = Object.values(filters).some((value) => value !== undefined);
	return (
		<Page
			title="Suppliers"
			narrow
			actions={<NewSupplierDialog onOpen={() => setCreated(undefined)} onCreated={setCreated} />}
		>
			{created && (
				<SuccessAlert>
					The supplier <SupplierLink id={created.id}>{created.name}</SupplierLink> has been created.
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
					label="Status"
					value={filters.status}
					names={ACTIVE_NAMES}
					onChange={(status) => onFilter({ status })}
				/>
			</search>
			<div
				aria-busy={suppliers.isPlaceholderData}
				className={suppliers.isPlaceholderData ? "opacity-60" : undefined}
			>
				<DataState
					query={suppliers}
					isEmpty={({ items }) => items.length === 0}
					empty={
						filtered ? (
							<div className="flex flex-wrap items-center gap-x-4 gap-y-3">
								<p>No suppliers match these filters.</p>
								<Button variant="outline" onClick={() => onFilter(NO_FILTERS)}>
									Clear filters
								</Button>
							</div>
						) : (
							"There are no suppliers yet."
						)
					}
				>
					{({ items, hasMore }) => (
						<>
							<SupplierTable suppliers={items} />
							<SupplierCards suppliers={items} />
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
	"Tax number",
	"City",
	{ name: "Country", className: FROM_LARGE },
	"Status",
];

function SupplierTable({ suppliers }: { suppliers: SupplierResponse[] }) {
	return (
		<Table label="Suppliers" head={COLUMNS}>
			{suppliers.map(({ id, name, taxNumber, address, active }) => (
				<tr key={id}>
					<td className="w-full max-w-0 truncate" title={name}>
						<SupplierLink id={id}>{name}</SupplierLink>
					</td>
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

function SupplierCards({ suppliers }: { suppliers: SupplierResponse[] }) {
	return (
		<ul aria-label="Suppliers" className="border-t border-line md:hidden">
			{suppliers.map(({ id, name, taxNumber, address, active }) => (
				<li key={id} className="grid gap-0.5 border-b py-2.5">
					<div className="flex items-start justify-between gap-3">
						<SupplierLink id={id}>{name}</SupplierLink>
						<ActiveMark active={active} />
					</div>
					<TaxNumberText value={taxNumber} />
					<span className="wrap-anywhere">
						{address.city}, {COUNTRY_NAMES[address.country]}
					</span>
				</li>
			))}
		</ul>
	);
}

function SupplierLink({ id, children }: { id: string; children: string }) {
	return (
		<Link
			to="/suppliers/$supplierId"
			params={{ supplierId: id }}
			className="font-semibold wrap-anywhere text-primary hover:underline"
		>
			{children}
		</Link>
	);
}
