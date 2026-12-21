import { useQuery } from "@tanstack/react-query";
import { useEffect, useRef, useState } from "react";
import { ApiError } from "#/api/ApiError";
import type { AccountResponse } from "#/api/generated/models";
import { DataState } from "#/components/DataState";
import { NotFoundPage } from "#/components/NotFoundPage";
import { Page } from "#/components/Page";
import { StaleNotice } from "#/components/StaleNotice";
import { AccountDetailsForm } from "#/features/accounts/AccountDetailsForm";
import { AccountStatusMark } from "#/features/accounts/AccountStatusMark";
import { accountQuery } from "#/features/accounts/accountQueries";

export function AccountPage({ id }: { id: string }) {
	const account = useQuery(accountQuery(id));
	if (account.error instanceof ApiError && account.error.status === 404) {
		return <NotFoundPage />;
	}
	return (
		<Page
			title={account.data?.name ?? "Account"}
			beside={account.data && <AccountStatusMark status={account.data.status} />}
		>
			<DataState query={account}>
				{(current) => (
					<AccountCard
						current={current}
						loading={account.isFetching}
						onLoad={async () => (await account.refetch()).data}
					/>
				)}
			</DataState>
		</Page>
	);
}

type CardProps = {
	/** The newest known data. */
	current: AccountResponse;
	loading: boolean;
	onLoad: () => Promise<AccountResponse | undefined>;
};

/**
 * Every part saves on its own, with the version the person has seen. Data that comes later from the background does not
 * replace typed text, so a change of somebody else is noticed at saving.
 */
function AccountCard({ current, loading, onLoad }: CardProps) {
	const [seen, setSeen] = useState(current);
	const [stale, setStale] = useState(false);
	const [loads, setLoads] = useState(0);
	const typing = useRef(false);

	useEffect(() => {
		if (!typing.current) {
			setSeen((before) => (current.version > before.version ? current : before));
		}
	}, [current]);

	return (
		<>
			{stale && (
				<StaleNotice
					loading={loading}
					onLoad={async () => {
						const newest = await onLoad();
						if (newest) {
							setSeen(newest);
							setStale(false);
							setLoads(loads + 1);
						}
					}}
				/>
			)}
			<div className="max-w-4xl">
				<AccountDetailsForm
					// Loaded data replaces the typed text, also when only the version is different.
					key={loads}
					account={seen}
					onTyping={(typed) => {
						typing.current = typed;
					}}
					onSaved={setSeen}
					onStale={() => setStale(true)}
				/>
			</div>
		</>
	);
}
