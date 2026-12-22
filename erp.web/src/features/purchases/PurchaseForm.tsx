import { useQuery } from "@tanstack/react-query";
import { type ReactNode, useRef, useState } from "react";
import {
	type CreatePurchaseRequest,
	Currency,
	type PreviewPurchaseRequest,
	type ProductResponse,
} from "#/api/generated/models";
import { placeErrors } from "#/api/placeErrors";
import { CurrencyField } from "#/components/CurrencyField";
import { ErrorAlert } from "#/components/ErrorAlert";
import { LeaveQuestion } from "#/components/LeaveQuestion";
import { MoneyText } from "#/components/MoneyText";
import { Section } from "#/components/Section";
import { SubmitButton } from "#/components/SubmitButton";
import { Button } from "#/components/ui/button";
import { useFieldFocus } from "#/components/useFieldFocus";
import { usePaused } from "#/components/usePaused";
import { ProductChoice } from "#/features/catalog/ProductChoice";
import { PurchaseLinesField } from "#/features/purchases/PurchaseLinesField";
import { purchasePreviewQuery } from "#/features/purchases/purchaseQueries";
import {
	checkPurchase,
	completeLines,
	fieldsOf,
	inCurrency,
	isTyped,
	MAX_LINES,
	newLine,
	TOO_MANY_LINES,
	type TypedPurchase,
} from "#/features/purchases/typedPurchase";
import { SupplierChoice } from "#/features/suppliers/SupplierChoice";
import { refusalText } from "#/texts/refusals";

type Props = {
	initial: TypedPurchase;
	submit: string;
	discardTitle: string;
	/** Saves the purchase. The page is left by the function it returns, without the question. */
	onSave: (purchase: CreatePurchaseRequest) => Promise<() => Promise<void>>;
	/** A refusal that has no field. */
	explain: (error: unknown) => ReactNode;
	/** Next to the button that saves. */
	children?: ReactNode;
};

/** The supplier and the products, for a new purchase and for a draft. */
export function PurchaseForm({ initial, submit, discardTitle, onSave, explain, children }: Props) {
	const [values, setValues] = useState(initial);
	/** From the first try on, the errors follow what is typed. */
	const [tried, setTried] = useState(false);
	const [saving, setSaving] = useState(false);
	const [refusal, setRefusal] = useState<unknown>(null);
	const { form, focus } = useFieldFocus();
	const { preview, last, fresh, waiting, current } = usePreview(values);
	const saved = useRef(false);

	const refused = placePurchaseErrors(refusal, values);
	const errors: Partial<Record<string, string>> = {
		// A supplier of a draft may no longer be active. The person learns it before the API refuses.
		supplierId:
			values.supplier?.active === false
				? refusalText("purchase_order.supplier_inactive")
				: undefined,
		lines: values.lines.length > MAX_LINES ? TOO_MANY_LINES : undefined,
		...refused.texts,
		...(tried && checkPurchase(values).errors),
	};

	/** The last total stays, but dimmed, until the next one comes. */
	const shown = waiting ? last : current;

	const change = (next: Partial<TypedPurchase>) => {
		setValues((before) => ({ ...before, ...next }));
		setRefusal(null);
	};

	const add = (product: ProductResponse) => {
		const at = values.lines.findIndex((line) => line.product.id === product.id);
		if (at < 0) {
			change({ lines: [...values.lines, newLine(product, values.currency)] });
		}
		focus(`lines[${at < 0 ? values.lines.length : at}].quantity`);
	};

	const save = async () => {
		const { purchase, errors } = checkPurchase(values);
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
			const leave = await onSave(purchase);
			saved.current = true;
			await leave();
		} catch (error) {
			setSaving(false);
			setRefusal(error);
			focus(placePurchaseErrors(error, values).first);
			// Only it can tell which product is no longer sold.
			preview.refetch();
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
			{/* What is typed now would not be in the purchase. */}
			<div inert={saving} className="grid gap-8">
				<Section title="Supplier">
					<div className="grid max-w-160 gap-4">
						<SupplierChoice
							value={values.supplier}
							onChoose={(supplier) => change({ supplier })}
							error={errors.supplierId}
						/>
					</div>
				</Section>
				<Section title="Products">
					<div className="max-w-160">
						<CurrencyField
							value={values.currency}
							onChange={(currency) => change(inCurrency(currency, values))}
							error={errors.currency}
						/>
					</div>
					{values.lines.length > 0 && (
						<PurchaseLinesField
							lines={values.lines}
							currency={values.currency}
							counted={new Map(last?.lines.map((line) => [line.productId, line]))}
							outdated={!fresh}
							onChange={(lines) => change({ lines })}
							onRemove={(removed) => {
								change({ lines: values.lines.filter((line) => line !== removed) });
								focus("lines");
							}}
							errors={errors}
						/>
					)}
					<div className="max-w-160">
						<ProductChoice
							name="lines"
							label="Add product"
							// The cost in the catalog says little about a price in EUR.
							amount={values.currency === Currency.PLN ? "cost" : null}
							onChoose={add}
							error={errors.lines}
						/>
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
					<div role="status" aria-busy={waiting} className="grid justify-items-end gap-1">
						<p className="flex gap-4">
							<span className="text-muted-foreground">Net total</span>
							<strong className={waiting ? "opacity-60" : undefined}>
								{shown ? <MoneyText value={shown.netTotal} /> : "–"}
							</strong>
						</p>
						{shown?.needsAnotherApprover && (
							<p className="text-sm">
								{values.currency === Currency.PLN
									? "Someone else has to approve such a large amount."
									: "At the exchange rate for today, someone else has to approve such a large amount."}
							</p>
						)}
					</div>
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

const placePurchaseErrors = (error: unknown, values: TypedPurchase) =>
	placeErrors(error, fieldsOf(values), {
		places: { "purchase_order.supplier_inactive": "supplierId" },
	});

/** Amounts from the API, a moment after the person stops typing. */
function usePreview({ currency, lines }: TypedPurchase) {
	const complete = completeLines(lines, currency);
	const wanted = JSON.stringify({ currency, lines: complete } satisfies PreviewPurchaseRequest);
	const asked = usePaused(wanted);
	const preview = useQuery(purchasePreviewQuery(JSON.parse(asked) as PreviewPurchaseRequest));
	/** Amounts in another currency than the chosen one would only mislead. */
	const last = preview.data?.netTotal.currency === currency ? preview.data : undefined;
	const all = lines.length > 0 && complete.length === lines.length;
	// With nothing to count there is nothing to wait for.
	const fresh =
		asked === wanted &&
		(complete.length === 0 || !(preview.isFetching || preview.isPlaceholderData));
	/** Only when it is about everything that is typed now. */
	const current = all && fresh ? last : undefined;
	return { preview, last, fresh, current, waiting: all && !current && !preview.error };
}
