import { useForm } from "@tanstack/react-form";
import { KeyRound } from "lucide-react";
import { useRef, useState } from "react";
import type { AccountResponse } from "#/api/generated/models";
import { isStale, placeErrors } from "#/api/placeErrors";
import { ErrorAlert } from "#/components/ErrorAlert";
import { DialogBody, DialogButtons, FormDialog } from "#/components/FormDialog";
import { Section } from "#/components/Section";
import { StaleNotice } from "#/components/StaleNotice";
import { Button } from "#/components/ui/button";
import type { AccountPartProps } from "#/features/accounts/AccountPage";
import { useGiveTemporaryPassword } from "#/features/accounts/accountQueries";
import { temporaryPasswordSchema } from "#/features/accounts/schemas";
import { TemporaryPasswordField } from "#/features/accounts/TemporaryPasswordField";

const place = (error: unknown) =>
	placeErrors(error, ["temporaryPassword"], {
		texts: { "account.weak_password": "Too short or too long." },
	});

type Props = Pick<AccountPartProps, "busy" | "onSaved"> & {
	account: AccountResponse;
	/** Something is entered in the card behind the window. */
	typed: boolean;
	loading: boolean;
	onLoad: () => Promise<boolean>;
};

export function AccountPassword({ busy, ...props }: Props) {
	const { account, onSaved } = props;
	const change = useGiveTemporaryPassword(account.id);
	return (
		<Section title="Signing in">
			<div className="justify-self-start">
				<FormDialog
					trigger={
						<Button variant="outline" disabled={busy} focusableWhenDisabled>
							<KeyRound aria-hidden />
							Set temporary password
						</Button>
					}
					title="Set a temporary password"
					discardTitle="Discard the password?"
					saving={change.isPending}
					onOpen={change.reset}
				>
					{(close) => (
						<PasswordForm
							{...props}
							change={change}
							onSaved={(saved, version) => {
								close();
								onSaved(saved, version);
							}}
						/>
					)}
				</FormDialog>
			</div>
			<p role="status" className="font-medium text-delivered empty:hidden">
				{change.isSuccess && "The temporary password has been set."}
			</p>
			<p className="text-muted-foreground">
				{account.mustChangePassword
					? "The password is temporary. It has to be changed at the next sign-in."
					: "Use it when the password is forgotten. It ends all sessions of this person."}
			</p>
		</Section>
	);
}

type FormProps = Omit<Props, "busy"> & { change: ReturnType<typeof useGiveTemporaryPassword> };

function PasswordForm({ account, change, typed, loading, onLoad, onSaved }: FormProps) {
	const element = useRef<HTMLFormElement>(null);
	/** Here and not in the card: the window covers it, and the password stays typed. */
	const [stale, setStale] = useState(false);
	const refused = place(change.error);
	const focus = () => element.current?.querySelector("input")?.focus();

	const form = useForm({
		defaultValues: { temporaryPassword: "" },
		validators: { onSubmit: temporaryPasswordSchema },
		onSubmitInvalid: focus,
		onSubmit: async ({ value }) => {
			try {
				const { version } = await change.mutateAsync({ ...value, version: account.version });
				onSaved({ mustChangePassword: true }, version);
			} catch (error) {
				if (isStale(error)) {
					setStale(true);
				} else if (place(error).first) {
					focus();
				}
			}
		},
	});

	return (
		<form
			ref={element}
			noValidate
			className="flex min-h-0 flex-col"
			onSubmit={(event) => {
				event.preventDefault();
				form.handleSubmit();
			}}
		>
			<DialogBody>
				{stale && (
					<StaleNotice
						typed={typed}
						loading={loading}
						onLoad={async () => {
							if (await onLoad()) {
								setStale(false);
								focus();
							}
						}}
					/>
				)}
				{refused.rest != null && !isStale(refused.rest) && <ErrorAlert error={refused.rest} />}
				<p>This ends all sessions of {account.name} at once.</p>
				<form.Field name="temporaryPassword">
					{(field) => (
						<TemporaryPasswordField
							value={field.state.value}
							onChange={field.handleChange}
							error={field.state.meta.errors[0]?.message ?? refused.texts.temporaryPassword}
						/>
					)}
				</form.Field>
			</DialogBody>
			<form.Subscribe selector={(state) => state.isSubmitting}>
				{(saving) => <DialogButtons saving={saving} submit="Set password" />}
			</form.Subscribe>
		</form>
	);
}
