import { useQuery } from "@tanstack/react-query";
import { Plus } from "lucide-react";
import { type ReactNode, useRef, useState } from "react";
import type { CreateInvoiceRequest, Currency, InvoiceTotalsResponse } from "#/api/generated/models";
import { placeErrors } from "#/api/placeErrors";
import { CurrencyField } from "#/components/CurrencyField";
import { DateField } from "#/components/DateField";
import { ErrorAlert } from "#/components/ErrorAlert";
import { LeaveQuestion } from "#/components/LeaveQuestion";
import { MoneyText } from "#/components/MoneyText";
import { Section } from "#/components/Section";
import { SubmitButton } from "#/components/SubmitButton";
import { Button } from "#/components/ui/button";
import { useFieldFocus } from "#/components/useFieldFocus";
import { usePaused } from "#/components/usePaused";
import { CustomerChoice } from "#/features/customers/CustomerChoice";
import { dueDateHint } from "#/features/invoices/dueDate";
import { InvoiceLinesField } from "#/features/invoices/InvoiceLinesField";
import { invoicePreviewQuery } from "#/features/invoices/invoiceQueries";
import {
	type CompleteLine,
	checkInvoice,
	completeLines,
	fieldsOf,
	isTyped,
	MAX_LINES,
	newLine,
	TOO_MANY_LINES,
	type TypedInvoice,
} from "#/features/invoices/typedInvoice";

type Props = {
	initial: TypedInvoice;
	submit: string;
	discardTitle: string;
	/** Saves the invoice. The page is left by the function it returns, without the question. */
	onSave: (invoice: CreateInvoiceRequest) => Promise<() => Promise<void>>;
	/** A refusal that has no field. */
	explain: (error: unknown) => ReactNode;
	/** Next to the button that saves. */
	children?: ReactNode;
};

/** The customer, the due date and the lines of an invoice that has no order. */
export function InvoiceForm({ initial, submit, discardTitle, onSave, explain, children }: Props) {
	const [values, setValues] = useState(initial);
	/** From the first try on, the errors follow what is typed. */
	const [tried, setTried] = useState(false);
	const [saving, setSaving] = useState(false);
	const [refusal, setRefusal] = useState<unknown>(null);
	const { form, focus } = useFieldFocus();
	const { preview, last, fresh, waiting, current } = usePreview(values);
	const saved = useRef(false);

	const refused = placeInvoiceErrors(refusal, values);
	const errors: Partial<Record<string, string>> = {
		lines: values.lines.length > MAX_LINES ? TOO_MANY_LINES : undefined,
		...refused.texts,
		...(tried && checkInvoice(values).errors),
	};

	const change = (next: Partial<TypedInvoice>) => {
		setValues((before) => ({ ...before, ...next }));
		setRefusal(null);
	};

	const save = async () => {
		const { invoice, errors } = checkInvoice(values);
		setTried(true);
		if (errors) {
			focus(fieldsOf(values).find((name) => errors[name]));
			return;
		}
		if (saving) {
			return;
		}
		setSaving(true);
		setRefusal(null);
		try {
			const leave = await onSave(invoice);
			saved.current = true;
			await leave();
		} catch (error) {
			setSaving(false);
			setRefusal(error);
			focus(placeInvoiceErrors(error, values).first);
		}
	};

	return (
		<form
			ref={form}
			noValidate
			className="grid max-w-268 gap-8"
			onSubmit={(event) => {
				event.preventDefault();
				save();
			}}
			onKeyDown={(event) => {
				// In a long form Enter in a field is a habit, not a decision to save.
				if (event.key === "Enter" && event.target instanceof HTMLInputElement) {
					event.preventDefault();
				}
			}}
		>
			{/* What is typed now would not be in the invoice. */}
			<div inert={saving} className="grid gap-8">
				<Section title="Customer and payment">
					<div className="grid max-w-160 gap-4">
						<CustomerChoice
							value={values.customer}
							onChoose={(customer) => change({ customer })}
							error={errors.customerId}
						/>
						<DateField
							label="Due date"
							name="dueDate"
							hint={dueDateHint(values.dueDate)}
							value={values.dueDate}
							onChange={(dueDate) => change({ dueDate })}
							error={errors.dueDate}
						/>
					</div>
				</Section>
				<Section title="Lines">
					<div className="max-w-160">
						<CurrencyField
							value={values.currency}
							onChange={(currency) => change({ currency })}
							error={errors.currency}
						/>
					</div>
					{values.lines.length > 0 && (
						<InvoiceLinesField
							lines={values.lines}
							currency={values.currency}
							counted={new Map(last?.lines.map((line) => [line.key, line]))}
							outdated={!fresh}
							onChange={(lines) => change({ lines })}
							onRemove={(removed) => {
								change({ lines: values.lines.filter((line) => line !== removed) });
								focus("lines");
							}}
							errors={errors}
						/>
					)}
					<div className="grid justify-items-start gap-1.5">
						<Button
							variant="outline"
							name="lines"
							aria-describedby={errors.lines ? "lines-error" : undefined}
							onClick={() => {
								change({ lines: [...values.lines, newLine(values.lines)] });
								focus(`lines[${values.lines.length}].name`);
							}}
						>
							<Plus aria-hidden />
							Add line
						</Button>
						{errors.lines && (
							<p id="lines-error" className="text-sm font-medium text-destructive">
								{errors.lines}
							</p>
						)}
					</div>
				</Section>
			</div>
			<div className="grid gap-4 border-t border-line pt-3.5">
				{refused.rest != null && explain(refused.rest)}
				{preview.error != null && (
					<ErrorAlert error={preview.error}>
						<Button variant="outline" className="text-foreground" onClick={() => preview.refetch()}>
							Count again
						</Button>
					</ErrorAlert>
				)}
				<div className="flex flex-wrap items-center justify-end gap-x-6 gap-y-3">
					{/* The last totals stay, but dimmed, until the next ones come. */}
					<Totals totals={(waiting ? last : current)?.totals} waiting={waiting} />
					<div className="flex flex-wrap gap-2">
						{children}
						<SubmitButton saving={saving}>{submit}</SubmitButton>
					</div>
				</div>
			</div>
			<LeaveQuestion
				title={discardTitle}
				isTyped={() => !saved.current && isTyped(values, initial)}
			/>
		</form>
	);
}

function Totals({ totals, waiting }: { totals?: InvoiceTotalsResponse; waiting: boolean }) {
	const sums = [
		["Net", totals?.net],
		["VAT", totals?.vat],
		["Gross", totals?.gross],
	] as const;
	return (
		<p
			role="status"
			aria-busy={waiting}
			className={`flex flex-wrap justify-end gap-x-6 gap-y-1 ${waiting ? "opacity-60" : ""}`}
		>
			{sums.map(([name, sum]) => (
				<span key={name} className="last:font-semibold">
					{name} {sum ? <MoneyText value={sum} /> : "–"}{" "}
				</span>
			))}
		</p>
	);
}

const placeInvoiceErrors = (error: unknown, values: TypedInvoice) =>
	placeErrors(error, fieldsOf(values), { places: { "invoice.customer_inactive": "customerId" } });

type Asked = { currency: Currency; lines: CompleteLine[] };

/** VAT and totals from the API, a moment after the person stops typing. */
function usePreview({ currency, lines }: TypedInvoice) {
	const complete = completeLines(lines, currency);
	const wanted = JSON.stringify({ currency, lines: complete } satisfies Asked);
	const asked = usePaused(wanted);
	const request = JSON.parse(asked) as Asked;
	const preview = useQuery(invoicePreviewQuery(request.currency, request.lines));
	/** Amounts in another currency than the chosen one would only mislead. */
	const last = preview.data?.totals.net.currency === currency ? preview.data : undefined;
	const all = lines.length > 0 && complete.length === lines.length;
	// With nothing to count there is nothing to wait for.
	const fresh =
		asked === wanted &&
		(complete.length === 0 || !(preview.isFetching || preview.isPlaceholderData));
	/** Only when it is about everything that is typed now. */
	const current = all && fresh ? last : undefined;
	return { preview, last, fresh, current, waiting: all && !current && !preview.error };
}
