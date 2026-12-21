import { useForm, useSelector } from "@tanstack/react-form";
import { useEffect, useRef } from "react";
import type { AccountResponse } from "#/api/generated/models";
import { isStale, placeErrors } from "#/api/placeErrors";
import { ErrorAlert } from "#/components/ErrorAlert";
import { Section } from "#/components/Section";
import { SubmitButton } from "#/components/SubmitButton";
import { TextField } from "#/components/TextField";
import type { AccountPartProps } from "#/features/accounts/AccountPage";
import { useChangeAccount } from "#/features/accounts/accountQueries";
import { accountDetailsSchema } from "#/features/accounts/schemas";

const FIELDS = [
	{ name: "name", label: "Name", type: "text", hint: undefined },
	{ name: "email", label: "E-mail", type: "email", hint: "Used to sign in" },
] as const;

const place = (error: unknown) =>
	placeErrors(error, ["name", "email"], { places: { "account.email_taken": "email" } });

type Props = AccountPartProps & {
	/** The data the person has seen. The version goes back with the change. */
	account: AccountResponse;
	onTyping: (typed: boolean) => void;
};

export function AccountDetailsForm({ account, busy, onTyping, onSaved, onStale }: Props) {
	const { name, email } = account;
	const change = useChangeAccount(account.id);
	const element = useRef<HTMLFormElement>(null);
	const refused = place(change.error);
	const focus = (field: string | undefined) =>
		element.current?.querySelector<HTMLInputElement>(`[name="${field}"]`)?.focus();

	const form = useForm({
		defaultValues: { name, email },
		validators: { onSubmit: accountDetailsSchema },
		onSubmitInvalid: ({ formApi }) =>
			focus(FIELDS.find((field) => !formApi.getFieldMeta(field.name)?.isValid)?.name),
		onSubmit: async ({ value }) => {
			const details = accountDetailsSchema.parse(value);
			try {
				const { version } = await change.mutateAsync({ ...details, version: account.version });
				onSaved(details, version);
			} catch (error) {
				if (isStale(error)) {
					onStale();
				} else {
					focus(place(error).first);
				}
			}
		},
	});

	const typed = useSelector(form.store, (state) => !state.isDefaultValue);
	useEffect(() => onTyping(typed), [typed, onTyping]);

	// Saved or loaded data takes the place of the typed text.
	useEffect(() => form.reset({ name, email }), [form, name, email]);

	return (
		<Section title="Details">
			{refused.rest != null && !isStale(refused.rest) && <ErrorAlert error={refused.rest} />}
			<form
				ref={element}
				noValidate
				className="grid gap-4"
				onSubmit={(event) => {
					event.preventDefault();
					form.handleSubmit();
				}}
			>
				{FIELDS.map(({ name, ...field }) => (
					<form.Field key={name} name={name}>
						{({ state, handleChange }) => (
							<TextField
								{...field}
								name={name}
								autoComplete="off"
								value={state.value}
								onChange={(event) => handleChange(event.target.value)}
								error={state.meta.errors[0]?.message ?? refused.texts[name]}
							/>
						)}
					</form.Field>
				))}
				<div className="flex items-center justify-end gap-3 border-t pt-2.5">
					<p role="status" className="font-medium text-delivered">
						{change.isSuccess && !typed && "Saved"}
					</p>
					<form.Subscribe selector={(state) => state.isSubmitting}>
						{(saving) => (
							<SubmitButton saving={saving} disabled={!typed || busy}>
								Save details
							</SubmitButton>
						)}
					</form.Subscribe>
				</div>
			</form>
		</Section>
	);
}
