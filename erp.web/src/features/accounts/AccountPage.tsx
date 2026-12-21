import { useQuery } from "@tanstack/react-query";
import { Link } from "@tanstack/react-router";
import { cn } from "cn";
import { Info, KeyRound } from "lucide-react";
import { useEffect, useState } from "react";
import { ApiError } from "#/api/ApiError";
import type { AccountResponse } from "#/api/generated/models";
import { DataState } from "#/components/DataState";
import { NotFoundPage } from "#/components/NotFoundPage";
import { Page } from "#/components/Page";
import { Section } from "#/components/Section";
import { StaleNotice } from "#/components/StaleNotice";
import { Alert, AlertTitle } from "#/components/ui/alert";
import { buttonVariants } from "#/components/ui/button";
import { AccountAccess } from "#/features/accounts/AccountAccess";
import { AccountDetailsForm } from "#/features/accounts/AccountDetailsForm";
import { AccountPassword } from "#/features/accounts/AccountPassword";
import { AccountRolesForm, OwnRoles } from "#/features/accounts/AccountRolesForm";
import { AccountStatusMark } from "#/features/accounts/AccountStatusMark";
import { accountQuery, isNextVersion, useIsChanging } from "#/features/accounts/accountQueries";
import { useMe } from "#/features/auth/authQueries";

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

/** What every part of the card gets. */
export type AccountPartProps = {
	/** Another part is saving. */
	busy: boolean;
	onSaved: (change: Partial<AccountResponse>, version: number) => void;
	onStale: () => void;
};

/**
 * Every part saves on its own, with the version the person has seen. Data that comes later from the background does not
 * replace what has been entered, so a change of somebody else is noticed at saving.
 */
function AccountCard({ current, loading, onLoad }: CardProps) {
	const own = useMe().id === current.id;
	const [seen, setSeen] = useState(current);
	const [stale, setStale] = useState(false);
	const [loads, setLoads] = useState(0);
	const [detailsTyped, setDetailsTyped] = useState(false);
	const [rolesTyped, setRolesTyped] = useState(false);
	const typed = detailsTyped || rolesTyped;

	useEffect(() => {
		if (!typed) {
			setSeen((before) => (current.version > before.version ? current : before));
		}
	}, [current, typed]);

	const part: AccountPartProps = {
		busy: useIsChanging(current.id),
		onSaved: (change, version) => {
			if (isNextVersion(version, seen.version)) {
				setSeen((before) => ({ ...before, ...change, version }));
			} else {
				setStale(true);
			}
		},
		onStale: () => setStale(true),
	};

	const load = async () => {
		const newest = await onLoad();
		if (newest) {
			setSeen(newest);
			setStale(false);
			setRolesTyped(false);
			setLoads(loads + 1);
		}
		return newest !== undefined;
	};

	return (
		// On a wide screen longer fields would only be harder to read.
		<div className="grid max-w-268 gap-4">
			{stale && <StaleNotice typed={typed} loading={loading} onLoad={load} />}
			{own && (
				<Alert role="note" className="bg-accent px-4 py-3">
					<Info aria-hidden />
					<AlertTitle>
						This is your account. Another administrator can change its roles, block it or set a
						temporary password.
					</AlertTitle>
				</Alert>
			)}
			<div className="grid items-start gap-x-8 gap-y-8 lg:grid-cols-[minmax(0,1fr)_21rem]">
				{/* Loaded data replaces everything entered, also when only the version is different. */}
				<div key={loads} className="grid min-w-0 gap-8">
					<AccountDetailsForm {...part} account={seen} onTyping={setDetailsTyped} />
					{own ? (
						<OwnRoles roles={seen.roles} />
					) : (
						<AccountRolesForm {...part} account={seen} onTyping={setRolesTyped} />
					)}
				</div>
				{own ? (
					<OwnPassword />
				) : (
					<div className="grid min-w-0 gap-8">
						<AccountAccess {...part} account={seen} />
						<AccountPassword
							busy={part.busy}
							onSaved={part.onSaved}
							account={seen}
							typed={typed}
							loading={loading}
							onLoad={load}
						/>
					</div>
				)}
			</div>
		</div>
	);
}

function OwnPassword() {
	return (
		<Section title="Your password">
			<Link
				to="/change-password"
				className={cn(buttonVariants({ variant: "outline" }), "justify-self-start")}
			>
				<KeyRound aria-hidden />
				Change password
			</Link>
			<p className="text-muted-foreground">You need your current password.</p>
		</Section>
	);
}
