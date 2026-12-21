import { useId, useRef, useState } from "react";
import type { AccountResponse, Role } from "#/api/generated/models";
import { isStale, placeErrors } from "#/api/placeErrors";
import { ErrorAlert } from "#/components/ErrorAlert";
import { Section } from "#/components/Section";
import { SubmitButton } from "#/components/SubmitButton";
import type { AccountPartProps } from "#/features/accounts/AccountPage";
import { useChangeRoles } from "#/features/accounts/accountQueries";
import { RoleChoice } from "#/features/accounts/RoleChoice";
import { refusalText } from "#/texts/refusals";
import { ROLE_HINTS, ROLE_NAMES } from "#/texts/roles";

type Props = AccountPartProps & {
	account: AccountResponse;
	onTyping: (typed: boolean) => void;
};

export function AccountRolesForm({ account, busy, onTyping, onSaved, onStale }: Props) {
	const id = useId();
	const change = useChangeRoles(account.id);
	const element = useRef<HTMLFormElement>(null);
	/** Nothing until the first click, so roles that come from the background are visible. */
	const [chosen, setChosen] = useState<Role[]>();
	const [missing, setMissing] = useState(false);

	const roles = chosen ?? account.roles;
	const typed = !sameRoles(roles, account.roles);
	const refused = placeErrors(change.error, ["roles"]);
	const error = missing ? refusalText("account.role_required") : refused.texts.roles;

	const choose = (next: Role[]) => {
		// It would be lost with the answer. A disabled field would lose the focus.
		if (change.isPending) {
			return;
		}
		setChosen(next);
		setMissing(false);
		onTyping(!sameRoles(next, account.roles));
	};

	const save = async () => {
		if (roles.length === 0) {
			setMissing(true);
			element.current?.querySelector("input")?.focus();
			return;
		}
		try {
			const { version } = await change.mutateAsync({ roles, version: account.version });
			setChosen(undefined);
			onTyping(false);
			onSaved({ roles }, version);
		} catch (error) {
			if (isStale(error)) {
				onStale();
			}
		}
	};

	return (
		<Section title="Roles">
			{refused.rest != null && !isStale(refused.rest) && <ErrorAlert error={refused.rest} />}
			<form
				ref={element}
				noValidate
				className="-mt-3.5 grid gap-2.5"
				onSubmit={(event) => {
					event.preventDefault();
					save();
				}}
			>
				<RoleRows value={roles} onChange={choose} errorId={error && `${id}-error`} />
				{error && (
					<p id={`${id}-error`} className="font-medium text-destructive">
						{error}
					</p>
				)}
				<div className="flex items-center justify-end gap-3">
					<p role="status" className="font-medium text-delivered">
						{change.isSuccess && !typed && "Saved"}
					</p>
					<SubmitButton saving={change.isPending} disabled={!typed || busy}>
						Save roles
					</SubmitButton>
				</div>
			</form>
		</Section>
	);
}

/** Nobody changes their own roles. */
export function OwnRoles({ roles }: { roles: Role[] }) {
	return (
		<Section title="Roles">
			<div className="-mt-3.5">
				<RoleRows value={roles} disabled onChange={() => {}} />
			</div>
			<p>You cannot change your own roles.</p>
		</Section>
	);
}

type RowsProps = {
	value: Role[];
	disabled?: boolean;
	onChange: (roles: Role[]) => void;
	errorId?: string;
};

function RoleRows({ value, disabled, onChange, errorId }: RowsProps) {
	return (
		<fieldset aria-label="Roles" aria-describedby={errorId} className="divide-y border-b">
			{(Object.keys(ROLE_NAMES) as Role[]).map((role) => (
				<RoleChoice
					key={role}
					role={role}
					value={value}
					disabled={disabled}
					onChange={onChange}
					className="flex gap-2.5 px-0.5 py-2 leading-snug"
				>
					<span className="grid flex-1 gap-x-2 sm:grid-cols-[6.5rem_1fr]">
						<span className="font-semibold">{ROLE_NAMES[role]}</span>
						<span className="text-muted-foreground">{ROLE_HINTS[role]}</span>
					</span>
				</RoleChoice>
			))}
		</fieldset>
	);
}

function sameRoles(one: Role[], other: Role[]) {
	return one.length === other.length && one.every((role) => other.includes(role));
}
