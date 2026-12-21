import { Ban, CircleCheck, LoaderCircle } from "lucide-react";
import { useState } from "react";
import type { AccountResponse } from "#/api/generated/models";
import { isStale } from "#/api/placeErrors";
import { ConfirmDialog } from "#/components/ConfirmDialog";
import { ErrorAlert } from "#/components/ErrorAlert";
import { Section } from "#/components/Section";
import { Button } from "#/components/ui/button";
import type { AccountPartProps } from "#/features/accounts/AccountPage";
import { AccountStatusMark } from "#/features/accounts/AccountStatusMark";
import { useChangeStatus } from "#/features/accounts/accountQueries";

type Props = AccountPartProps & { account: AccountResponse };

export function AccountAccess({ account, busy, onSaved, onStale }: Props) {
	const change = useChangeStatus(account.id);
	const [asking, setAsking] = useState(false);
	const active = account.status === "active";
	const Icon = change.isPending ? LoaderCircle : active ? Ban : CircleCheck;

	const save = async () => {
		const status = active ? "blocked" : "active";
		try {
			const { version } = await change.mutateAsync({ status, version: account.version });
			onSaved({ status }, version);
		} catch (error) {
			if (isStale(error)) {
				onStale();
			}
		}
	};

	return (
		<Section title="Access">
			{change.error != null && !isStale(change.error) && <ErrorAlert error={change.error} />}
			<div role="status">
				<AccountStatusMark status={account.status} />
			</div>
			{/* One button for both, so it keeps the focus after the change. */}
			<Button
				variant="outline"
				className={`justify-self-start ${active ? "border-destructive text-destructive" : ""}`}
				disabled={busy || change.isPending}
				aria-busy={change.isPending}
				focusableWhenDisabled
				onClick={() => (active ? setAsking(true) : save())}
			>
				<Icon className={change.isPending ? "animate-spin" : undefined} aria-hidden />
				{active ? "Block account" : "Unblock account"}
			</Button>
			<p className="text-muted-foreground">
				{active
					? "Blocking ends all sessions at once and prevents signing in."
					: "This person cannot sign in until the account is unblocked."}
			</p>
			<ConfirmDialog
				open={asking}
				title={`Block ${account.name}?`}
				keep="Keep active"
				confirm="Block account"
				onKeep={() => setAsking(false)}
				onConfirm={() => {
					setAsking(false);
					save();
				}}
			>
				This ends all sessions of this person at once. They cannot sign in again until an
				administrator unblocks the account.
			</ConfirmDialog>
		</Section>
	);
}
