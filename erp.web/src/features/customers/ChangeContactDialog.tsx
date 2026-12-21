import { useForm, useSelector } from "@tanstack/react-form";
import { useRef } from "react";
import type { VersionResponse } from "#/api/generated/models";
import { isStale, placeErrors } from "#/api/placeErrors";
import { TextField } from "#/components/TextField";
import {
	ChangeCustomerDialog,
	ChangeCustomerForm,
} from "#/features/customers/ChangeCustomerDialog";
import { CONTACT_FIELDS, type ContactPart } from "#/features/customers/CustomerForm";
import type { ChangeProps } from "#/features/customers/CustomerParts";
import { contactFormSchema } from "#/features/customers/schemas";
import { useOpenedCustomer } from "#/features/customers/useOpenedCustomer";
import { CUSTOMER_PART_NAMES } from "#/texts/customers";

type Props = ChangeProps & {
	part: ContactPart;
	/** The mutation behind the form. */
	change: { error: unknown; reset: () => void };
	onSave: (text: string, version: number) => Promise<VersionResponse>;
};

/** One text: the e-mail or the phone. */
export function ChangeContactDialog({ busy, onOpen, ...props }: Props) {
	const { part, change, onSaved } = props;
	return (
		<ChangeCustomerDialog
			name={CUSTOMER_PART_NAMES[part]}
			busy={busy}
			onOpen={() => {
				change.reset();
				onOpen();
			}}
		>
			{(close) => (
				<ContactForm
					{...props}
					onSaved={(saved, version) => {
						close();
						onSaved(saved, version);
					}}
				/>
			)}
		</ChangeCustomerDialog>
	);
}

type FormProps = Omit<Props, "busy" | "onOpen">;

function ContactForm({ part, customer, change, onSave, onSaved, onRead }: FormProps) {
	const element = useRef<HTMLFormElement>(null);
	const { opened, stale, loading, load, onStale } = useOpenedCustomer(customer, onRead);
	const refused = placeErrors(change.error, [part]);
	const focus = () => element.current?.querySelector("input")?.focus();

	const form = useForm({
		defaultValues: { text: opened[part] },
		validators: { onSubmit: contactFormSchema },
		onSubmit: async ({ value }) => {
			const { text } = contactFormSchema.parse(value);
			try {
				const { version } = await onSave(text, opened.version);
				onSaved({ [part]: text }, version);
			} catch (error) {
				if (isStale(error)) {
					onStale();
				} else if (placeErrors(error, [part]).first) {
					focus();
				}
			}
		},
	});

	return (
		<ChangeCustomerForm
			element={element}
			stale={stale}
			loading={loading}
			error={refused.rest}
			saving={useSelector(form.store, (state) => state.isSubmitting)}
			onSubmit={form.handleSubmit}
			onLoad={async () => {
				const newest = await load();
				if (newest) {
					form.reset({ text: newest[part] });
					focus();
				}
			}}
		>
			<form.Field name="text">
				{({ state, handleChange }) => (
					<TextField
						{...CONTACT_FIELDS[part]}
						name={part}
						value={state.value}
						onChange={(event) => handleChange(event.target.value)}
						error={refused.texts[part]}
					/>
				)}
			</form.Field>
		</ChangeCustomerForm>
	);
}
