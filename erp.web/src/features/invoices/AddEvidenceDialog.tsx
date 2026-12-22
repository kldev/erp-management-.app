import { useForm } from "@tanstack/react-form";
import { Plus } from "lucide-react";
import { useRef } from "react";
import type { EvidenceKind, InvoiceResponse } from "#/api/generated/models";
import { placeErrors } from "#/api/placeErrors";
import { DateField } from "#/components/DateField";
import { ErrorAlert } from "#/components/ErrorAlert";
import { DialogBody, DialogButtons, FormDialog } from "#/components/FormDialog";
import { SelectField } from "#/components/SelectField";
import { StaleNotice } from "#/components/StaleNotice";
import { TextField } from "#/components/TextField";
import { Button } from "#/components/ui/button";
import { useOpened } from "#/components/useOpened";
import type { useAddEvidence } from "#/features/invoices/invoiceQueries";
import { isOutdated } from "#/features/invoices/isOutdated";
import { type EvidenceValues, evidenceFormSchema } from "#/features/invoices/schemas";
import { EVIDENCE_KIND_NAMES } from "#/texts/invoices";

/** From top to bottom, so the first wrong one gets the focus. */
const FIELDS = ["kind", "documentNumber", "documentDate"] as const;

const KINDS = Object.entries(EVIDENCE_KIND_NAMES).map(([value, name]) => ({ value, name }));

const place = (error: unknown) =>
	placeErrors(error, FIELDS, {
		texts: { "general.out_of_range": "The date cannot be later than today or before 2000." },
	});

type Props = {
	invoice: InvoiceResponse;
	add: ReturnType<typeof useAddEvidence>;
	/** Something else is being saved. */
	busy: boolean;
	onOpen: () => void;
	onRead: () => Promise<InvoiceResponse | undefined>;
};

export function AddEvidenceDialog({ busy, onOpen, ...props }: Props) {
	return (
		<FormDialog
			trigger={
				<Button
					variant="outline"
					className="justify-self-start"
					disabled={busy}
					focusableWhenDisabled
				>
					<Plus aria-hidden />
					Add evidence
				</Button>
			}
			title="Add evidence"
			discardTitle="Discard this evidence?"
			onOpen={onOpen}
		>
			{(close) => <AddEvidenceForm {...props} onSaved={close} />}
		</FormDialog>
	);
}

type FormProps = Omit<Props, "busy" | "onOpen"> & { onSaved: () => void };

const EMPTY: EvidenceValues = { kind: "cmr", documentNumber: "", documentDate: "" };

function AddEvidenceForm({ invoice, add, onRead, onSaved }: FormProps) {
	const element = useRef<HTMLFormElement>(null);
	const { opened, stale, loading, load, onStale } = useOpened(invoice, onRead);
	const refused = place(add.error);
	const focus = (name: string | undefined) =>
		element.current?.querySelector<HTMLElement>(`[name="${name}"]`)?.focus();

	const form = useForm({
		defaultValues: EMPTY,
		validators: { onSubmit: evidenceFormSchema },
		onSubmitInvalid: ({ formApi }) =>
			focus(FIELDS.find((name) => !formApi.getFieldMeta(name)?.isValid)),
		onSubmit: async ({ value }) => {
			try {
				await add.mutateAsync({ ...evidenceFormSchema.parse(value), version: opened.version });
				onSaved();
			} catch (error) {
				if (isOutdated(error)) {
					onStale();
				} else {
					focus(place(error).first);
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
								add.reset();
								focus("documentNumber");
							}
						}}
					/>
				)}
				{refused.rest != null && !isOutdated(refused.rest) && <ErrorAlert error={refused.rest} />}
				<form.Field name="kind">
					{({ state, handleChange }) => (
						<SelectField
							label="Document"
							name="kind"
							options={KINDS}
							value={state.value}
							onChange={(event) => handleChange(event.target.value as EvidenceKind)}
							error={state.meta.errors[0]?.message ?? refused.texts.kind}
						/>
					)}
				</form.Field>
				<form.Field name="documentNumber">
					{({ state, handleChange }) => (
						<TextField
							label="Number"
							name="documentNumber"
							autoComplete="off"
							value={state.value}
							onChange={(event) => handleChange(event.target.value)}
							error={state.meta.errors[0]?.message ?? refused.texts.documentNumber}
						/>
					)}
				</form.Field>
				<form.Field name="documentDate">
					{({ state, handleChange }) => (
						<DateField
							label="Date"
							name="documentDate"
							hint="The one on the document"
							value={state.value}
							onChange={handleChange}
							error={state.meta.errors[0]?.message ?? refused.texts.documentDate}
						/>
					)}
				</form.Field>
			</DialogBody>
			<form.Subscribe selector={(state) => state.isSubmitting}>
				{(saving) => <DialogButtons saving={saving} submit="Add evidence" />}
			</form.Subscribe>
		</form>
	);
}
