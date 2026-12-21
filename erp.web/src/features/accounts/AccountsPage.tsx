import { useQuery } from "@tanstack/react-query";
import { Link } from "@tanstack/react-router";
import { KeyRound } from "lucide-react";
import { useState } from "react";
import type { AccountResponse } from "#/api/generated/models";
import { DataState } from "#/components/DataState";
import { FilterSelect } from "#/components/FilterSelect";
import { Page } from "#/components/Page";
import { Paging } from "#/components/Paging";
import { SearchField } from "#/components/SearchField";
import { SuccessAlert } from "#/components/SuccessAlert";
import { Table } from "#/components/Table";
import { Button } from "#/components/ui/button";
import { AccountStatusMark } from "#/features/accounts/AccountStatusMark";
import { accountsQuery } from "#/features/accounts/accountQueries";
import { type NewAccount, NewAccountDialog } from "#/features/accounts/NewAccountDialog";
import { type AccountFilters, SEARCH_LENGTH } from "#/features/accounts/schemas";
import { ACCOUNT_STATUS_NAMES } from "#/texts/accounts";
import { ROLE_NAMES, roleNames } from "#/texts/roles";

type Props = {
	filters: AccountFilters;
	/** Changes some filters and goes to the first page, unless the change names another one. */
	onFilter: (change: AccountFilters, options?: { replace: boolean }) => void;
};

const NO_FILTERS = { search: undefined, status: undefined, role: undefined };

export function AccountsPage({ filters, onFilter }: Props) {
	const accounts = useQuery(accountsQuery(filters));
	const [created, setCreated] = useState<NewAccount>();
	return (
		<Page
			title="Accounts"
			narrow
			actions={<NewAccountDialog onOpen={() => setCreated(undefined)} onCreated={setCreated} />}
		>
			{created && (
				<SuccessAlert>
					The account of <AccountLink {...created} /> has been created.
				</SuccessAlert>
			)}
			<search className="flex flex-wrap items-center gap-x-4 gap-y-3">
				<SearchField
					label="Name or e-mail"
					value={filters.search}
					maxLength={SEARCH_LENGTH}
					// One step of the Back button leaves the list, not a letter of the text.
					onSearch={(search) => onFilter({ search }, { replace: true })}
				/>
				<FilterSelect
					label="Status"
					value={filters.status}
					names={ACCOUNT_STATUS_NAMES}
					onChange={(status) => onFilter({ status })}
				/>
				<FilterSelect
					label="Role"
					value={filters.role}
					names={ROLE_NAMES}
					onChange={(role) => onFilter({ role })}
				/>
			</search>
			<div
				aria-busy={accounts.isPlaceholderData}
				className={accounts.isPlaceholderData ? "opacity-60" : undefined}
			>
				<DataState
					query={accounts}
					isEmpty={({ items }) => items.length === 0}
					empty={
						<div className="flex flex-wrap items-center gap-x-4 gap-y-3">
							<p>No accounts match these filters.</p>
							<Button variant="outline" onClick={() => onFilter(NO_FILTERS)}>
								Clear filters
							</Button>
						</div>
					}
				>
					{({ items, hasMore }) => (
						<>
							<AccountTable accounts={items} />
							<AccountCards accounts={items} />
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

function AccountTable({ accounts }: { accounts: AccountResponse[] }) {
	return (
		<Table label="Accounts" head={["Name", "E-mail", "Roles", "Password", "Status"]}>
			{accounts.map((account) => (
				<tr key={account.id}>
					<td>
						<AccountLink {...account} />
					</td>
					<td className="wrap-anywhere">{account.email}</td>
					<td>{roleNames(account.roles)}</td>
					<td className="whitespace-nowrap">
						{account.mustChangePassword ? (
							<TemporaryPasswordMark />
						) : (
							<span className="text-muted-foreground">Own</span>
						)}
					</td>
					<td>
						<AccountStatusMark status={account.status} />
					</td>
				</tr>
			))}
		</Table>
	);
}

function AccountCards({ accounts }: { accounts: AccountResponse[] }) {
	return (
		<ul aria-label="Accounts" className="border-t border-line md:hidden">
			{accounts.map((account) => (
				<li key={account.id} className="grid gap-0.5 border-b py-2.5">
					<div className="flex items-start justify-between gap-3">
						<AccountLink {...account} />
						<AccountStatusMark status={account.status} />
					</div>
					<span className="wrap-anywhere text-muted-foreground">{account.email}</span>
					<span>{roleNames(account.roles)}</span>
					{account.mustChangePassword && <TemporaryPasswordMark />}
				</li>
			))}
		</ul>
	);
}

function AccountLink({ id, name }: { id: string; name: string }) {
	return (
		<Link
			to="/accounts/$accountId"
			params={{ accountId: id }}
			className="font-semibold wrap-anywhere text-primary hover:underline"
		>
			{name}
		</Link>
	);
}

function TemporaryPasswordMark() {
	return (
		<span className="inline-flex items-center gap-1.5 font-semibold text-pending">
			<KeyRound className="size-4" aria-hidden />
			Temporary
			<span className="sr-only md:hidden"> password</span>
		</span>
	);
}
