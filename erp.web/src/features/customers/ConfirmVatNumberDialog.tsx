import { useForm } from "@tanstack/react-form";
import { BadgeCheck } from "lucide-react";
import { type RefObject, useRef } from "react";
import type { CustomerResponse } from "#/api/generated/models";
import { isStale, placeErrors } from "#/api/placeErrors";
import { ErrorAlert } from "#/components/ErrorAlert";
import { DialogBody, DialogButtons, FormDialog } from "#/components/FormDialog";
import { StaleNotice } from "#/components/StaleNotice";
import { TaxNumberText } from "#/components/TaxNumberText";
import { TextField } from "#/components/TextField";
import { Button } from "#/components/ui/button";
import { useOpened } from "#/components/useOpened";
import { isRefusedByVies, useConfirmVatNumber } from "#/features/customers/customerQueries";
import { confirmationFormSchema } from "#/features/customers/schemas";

type Props = {
	customer: CustomerResponse;
	/** Another change of this customer is being saved. */
	busy: boolean;
	onRead: () => Promise<CustomerResponse | undefined>;
	/** Takes the place of the button after a confirmation. */
	result: RefObject<HTMLElement | null>;
};

/** For the days when VIES does not answer. */
export function ConfirmVatNumberDialog({ busy, result, ...props }: Props) {
	const sent = useRef(false);
	const confirm = useConfirmVatNumber(props.customer.id);
	return (
		<FormDialog
			trigger={
				<Button
					variant="outline"
					size="sm"
					className="justify-self-start"
					disabled={busy}
					focusableWhenDisabled
				>
					<BadgeCheck aria-hidden />
					Confirm without VIES
				</Button>
			}
			title="Confirm without VIES"
			discardTitle="Discard the confirmation?"
			onOpen={() => {
				sent.current = false;
				confirm.reset();
			}}
			finalFocus={() => (sent.current ? result.current : true)}
		>
			{(close) => <ConfirmForm {...props} sent={sent} confirm={confirm} onSaved={close} />}
		</FormDialog>
	);
}

type FormProps = Omit<Props, "busy" | "result"> & {
	/** Whether the result on the page may already take the place of this window. */
	sent: RefObject<boolean>;
	confirm: ReturnType<typeof useConfirmVatNumber>;
	onSaved: () => void;
};

function ConfirmForm({ customer, onRead, sent, confirm, onSaved }: FormProps) {
	const element = useRef<HTMLFormElement>(null);
	// Nobody confirms a number that they have not seen.
	const { opened, stale, loading, load, onStale } = useOpened(customer, onRead);
	const refused = placeErrors(confirm.error, ["note"]);
	const focus = () => element.current?.querySelector("input")?.focus();

	const form = useForm({
		defaultValues: { note: "" },
		validators: { onSubmit: confirmationFormSchema },
		onSubmitInvalid: focus,
		onSubmit: async ({ value }) => {
			try {
				const { note } = confirmationFormSchema.parse(value);
				sent.current = true;
				await confirm.mutateAsync({ note, version: opened.version });
				onSaved();
			} catch (error) {
				if (!isRefusedByVies(error)) {
					sent.current = false;
				}
				if (isStale(error)) {
					onStale();
				} else if (placeErrors(error, ["note"]).first) {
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
						typed={false}
						loading={loading}
						onLoad={async () => {
							if (await load()) {
								confirm.reset();
								focus();
							}
						}}
					/>
				)}
				{refused.rest != null && !isStale(refused.rest) && <ErrorAlert error={refused.rest} />}
				<p>
					<strong>
						<TaxNumberText value={opened.taxNumber} />
					</strong>{" "}
					will count as valid until the end of today. Goods delivered to another EU country can then
					be invoiced with 0% VAT.
				</p>
				<form.Field name="note">
					{({ state, handleChange }) => (
						<TextField
							label="How it was checked"
							name="note"
							autoComplete="off"
							hint="E.g. a certificate from the tax office. It stays on the invoice."
							value={state.value}
							onChange={(event) => handleChange(event.target.value)}
							error={state.meta.errors[0]?.message ?? refused.texts.note}
						/>
					)}
				</form.Field>
			</DialogBody>
			<form.Subscribe selector={(state) => state.isSubmitting}>
				{(saving) => <DialogButtons saving={saving} submit="Confirm number" />}
			</form.Subscribe>
		</form>
	);
}
