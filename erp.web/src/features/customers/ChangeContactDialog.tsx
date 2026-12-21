import { useForm } from "@tanstack/react-form";
import { Pencil } from "lucide-react";
import { useRef } from "react";
import type { CustomerResponse, VersionResponse } from "#/api/generated/models";
import { isStale, placeErrors } from "#/api/placeErrors";
import { ErrorAlert } from "#/components/ErrorAlert";
import { DialogBody, DialogButtons, FormDialog } from "#/components/FormDialog";
import { StaleNotice } from "#/components/StaleNotice";
import { TextField } from "#/components/TextField";
import { Button } from "#/components/ui/button";
import { CONTACT_FIELDS, type ContactPart } from "#/features/customers/CustomerForm";
import { contactFormSchema } from "#/features/customers/schemas";
import { useOpenedCustomer } from "#/features/customers/useOpenedCustomer";
import { CONTACT_NAMES } from "#/texts/customers";

type Props = {
	part: ContactPart;
	/** The data on the page. */
	customer: CustomerResponse;
	/** Another change of this customer is being saved. */
	busy: boolean;
	/** The mutation behind the form. */
	change: { error: unknown; reset: () => void };
	onOpen: () => void;
	onSave: (text: string, version: number) => Promise<VersionResponse>;
	onSaved: (change: Partial<CustomerResponse>, version: number) => void;
	/** Reads the customer after somebody else has changed it. */
	onRead: () => Promise<CustomerResponse | undefined>;
};

/** The button and the window of one text: the e-mail or the phone. */
export function ChangeContactDialog({ busy, onOpen, ...props }: Props) {
	const { part, change, onSaved } = props;
	return (
		<FormDialog
			trigger={
				<Button variant="outline" size="sm" disabled={busy} focusableWhenDisabled>
					<Pencil aria-hidden />
					Change {CONTACT_NAMES[part]}
				</Button>
			}
			title={`Change ${CONTACT_NAMES[part]}`}
			discardTitle={`Discard the new ${CONTACT_NAMES[part]}?`}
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
		</FormDialog>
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
						typed
						loading={loading}
						onLoad={async () => {
							const newest = await load();
							if (newest) {
								form.reset({ text: newest[part] });
								focus();
							}
						}}
					/>
				)}
				{refused.rest != null && !isStale(refused.rest) && <ErrorAlert error={refused.rest} />}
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
			</DialogBody>
			<form.Subscribe selector={(state) => state.isSubmitting}>
				{(saving) => <DialogButtons saving={saving} submit="Save" />}
			</form.Subscribe>
		</form>
	);
}
