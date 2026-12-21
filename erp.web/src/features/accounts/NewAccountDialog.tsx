import { useForm } from "@tanstack/react-form";
import { Plus } from "lucide-react";
import { useRef } from "react";
import type { CreateAccountRequest } from "#/api/generated/models";
import { placeErrors } from "#/api/placeErrors";
import { ErrorAlert } from "#/components/ErrorAlert";
import { DialogBody, DialogButtons, FormDialog } from "#/components/FormDialog";
import { TextField } from "#/components/TextField";
import { Button } from "#/components/ui/button";
import { useCreateAccount } from "#/features/accounts/accountQueries";
import { RolesField } from "#/features/accounts/RolesField";
import { newAccountSchema } from "#/features/accounts/schemas";
import { TemporaryPasswordField } from "#/features/accounts/TemporaryPasswordField";

/** From top to bottom, so the first wrong one gets the focus. */
const FIELDS = ["name", "email", "temporaryPassword", "roles"] as const;

const EMPTY: CreateAccountRequest = { name: "", email: "", temporaryPassword: "", roles: [] };

const place = (error: unknown) =>
	placeErrors(error, FIELDS, {
		places: { "account.email_taken": "email" },
		texts: { "account.weak_password": "Too short or too long." },
	});

export type NewAccount = { id: string; name: string };

type Props = { onOpen: () => void; onCreated: (account: NewAccount) => void };

export function NewAccountDialog({ onOpen, onCreated }: Props) {
	const create = useCreateAccount();
	return (
		<FormDialog
			trigger={
				<Button>
					<Plus aria-hidden />
					New account
				</Button>
			}
			title="New account"
			discardTitle="Discard the new account?"
			saving={create.isPending}
			onOpen={() => {
				create.reset();
				onOpen();
			}}
		>
			{(close) => (
				<NewAccountForm
					create={create}
					onCreated={(account) => {
						close();
						onCreated(account);
					}}
				/>
			)}
		</FormDialog>
	);
}

type FormProps = {
	create: ReturnType<typeof useCreateAccount>;
	onCreated: (account: NewAccount) => void;
};

function NewAccountForm({ create, onCreated }: FormProps) {
	const element = useRef<HTMLFormElement>(null);
	const refused = place(create.error);
	const focus = (name: string | undefined) =>
		element.current?.querySelector<HTMLInputElement>(`[name="${name}"]`)?.focus();

	const form = useForm({
		defaultValues: EMPTY,
		validators: { onSubmit: newAccountSchema },
		onSubmitInvalid: ({ formApi }) =>
			focus(FIELDS.find((name) => !formApi.getFieldMeta(name)?.isValid)),
		onSubmit: async ({ value }) => {
			try {
				const { id } = await create.mutateAsync(value);
				onCreated({ id, name: value.name.trim() });
			} catch (error) {
				focus(place(error).first);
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
				{refused.rest != null && <ErrorAlert error={refused.rest} />}
				<form.Field name="name">
					{(field) => (
						<TextField
							label="Name"
							name="name"
							autoComplete="off"
							value={field.state.value}
							onChange={(event) => field.handleChange(event.target.value)}
							error={field.state.meta.errors[0]?.message ?? refused.texts.name}
						/>
					)}
				</form.Field>
				<form.Field name="email">
					{(field) => (
						<TextField
							label="E-mail"
							name="email"
							type="email"
							autoComplete="off"
							value={field.state.value}
							onChange={(event) => field.handleChange(event.target.value)}
							error={field.state.meta.errors[0]?.message ?? refused.texts.email}
						/>
					)}
				</form.Field>
				<form.Field name="temporaryPassword">
					{(field) => (
						<TemporaryPasswordField
							value={field.state.value}
							onChange={field.handleChange}
							error={field.state.meta.errors[0]?.message ?? refused.texts.temporaryPassword}
						/>
					)}
				</form.Field>
				<form.Field name="roles">
					{(field) => (
						<RolesField
							value={field.state.value}
							onChange={field.handleChange}
							error={field.state.meta.errors[0]?.message ?? refused.texts.roles}
						/>
					)}
				</form.Field>
			</DialogBody>
			{/* The mutation starts only after the validation, too late for a double click. */}
			<form.Subscribe selector={(state) => state.isSubmitting}>
				{(saving) => <DialogButtons saving={saving} submit="Create account" />}
			</form.Subscribe>
		</form>
	);
}
