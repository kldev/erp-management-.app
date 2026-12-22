import { useQuery } from "@tanstack/react-query";
import { Link, useNavigate } from "@tanstack/react-router";
import { useRef, useState } from "react";
import { ApiError } from "#/api/ApiError";
import {
	CountryCode,
	Currency,
	type CustomerResponse,
	type PreviewOrderRequest,
	type ProductResponse,
} from "#/api/generated/models";
import { placeErrors } from "#/api/placeErrors";
import { newRequestKey } from "#/api/requestKey";
import { CurrencyField } from "#/components/CurrencyField";
import { ErrorAlert } from "#/components/ErrorAlert";
import { ExchangeRateText } from "#/components/ExchangeRateText";
import { LeaveQuestion } from "#/components/LeaveQuestion";
import { MoneyText } from "#/components/MoneyText";
import { Page } from "#/components/Page";
import { Section } from "#/components/Section";
import { SubmitButton } from "#/components/SubmitButton";
import { Button } from "#/components/ui/button";
import { Skeleton } from "#/components/ui/skeleton";
import { useFieldFocus } from "#/components/useFieldFocus";
import { usePaused } from "#/components/usePaused";
import { ProductChoice } from "#/features/catalog/ProductChoice";
import { CustomerChoice } from "#/features/customers/CustomerChoice";
import { customerQuery } from "#/features/customers/customerQueries";
import { DeliveryFields } from "#/features/orders/DeliveryFields";
import {
	checkNewOrder,
	completeLines,
	fieldsOf,
	isTyped,
	MAX_LINES,
	type NewOrder,
	TOO_MANY_LINES,
} from "#/features/orders/newOrder";
import { OrderLinesField } from "#/features/orders/OrderLinesField";
import { orderPreviewQuery, useCreateOrder } from "#/features/orders/orderQueries";

/** The customer may come from the address. Without an active one the person chooses. */
export function NewOrderPage({ customerId }: { customerId: string | undefined }) {
	const customer = useQuery({ ...customerQuery(customerId ?? ""), enabled: !!customerId });
	return (
		<Page title="New order">
			{customer.isLoading ? (
				<div role="status" className="grid max-w-268 gap-2">
					<span className="sr-only">Loading</span>
					<Skeleton className="h-8" />
					<Skeleton className="h-8" />
				</div>
			) : (
				<NewOrderForm given={customer.data?.active ? customer.data : null} />
			)}
		</Page>
	);
}

function NewOrderForm({ given }: { given: CustomerResponse | null }) {
	const navigate = useNavigate();
	const create = useCreateOrder();
	/** One for the whole form, so an order sent twice is still one order. */
	const [key] = useState(newRequestKey);
	const [values, setValues] = useState<NewOrder>({
		customer: given,
		currency: Currency.PLN,
		delivery: "customer",
		address: { street: "", postalCode: "", city: "", country: CountryCode.PL },
		lines: [],
	});
	/** From the first try on, the errors follow what is typed. */
	const [tried, setTried] = useState(false);
	const [saving, setSaving] = useState(false);
	const [refusal, setRefusal] = useState<unknown>(null);
	const { form, focus } = useFieldFocus();
	const { preview, last, fresh, waiting, current } = usePreview(values);
	const saved = useRef(false);

	const refused = placeOrderErrors(refusal, values);
	const errors: Partial<Record<string, string>> = {
		lines: values.lines.length > MAX_LINES ? TOO_MANY_LINES : undefined,
		...refused.texts,
		...(tried && checkNewOrder(values).errors),
	};
	/** The last total stays, but dimmed, until the next one comes. */
	const shown = waiting ? last : current;

	const change = (next: Partial<NewOrder>) => {
		setValues((before) => ({ ...before, ...next }));
		setRefusal(null);
	};

	const add = (product: ProductResponse) => {
		const at = values.lines.findIndex((line) => line.product.id === product.id);
		if (at < 0) {
			change({ lines: [...values.lines, { product, quantity: "1", discount: "" }] });
		}
		focus(`lines[${at < 0 ? values.lines.length : at}].quantity`);
	};

	const save = async () => {
		const { order, errors } = checkNewOrder(values);
		setTried(true);
		if (errors) {
			focus(fieldsOf(values).find((name) => errors[name]));
			return;
		}
		// Nobody orders without seeing the total.
		if (!current || saving) {
			return;
		}
		setSaving(true);
		setRefusal(null);
		try {
			const { id } = await create.mutateAsync({ key, order, expected: current.netTotal });
			saved.current = true;
			// The way back leads to the list and not to an empty form.
			await navigate({ to: "/orders/$orderId", params: { orderId: id }, replace: true });
		} catch (error) {
			setSaving(false);
			setRefusal(error);
			focus(placeOrderErrors(error, values).first);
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
				// In a long form Enter in a field is a habit, not a decision to order.
				if (event.key === "Enter" && event.target instanceof HTMLInputElement) {
					event.preventDefault();
				}
			}}
		>
			{/* What is typed now would not be in the order. */}
			<div inert={saving} className="grid gap-8">
				<Section title="Customer and delivery">
					<div className="grid max-w-160 gap-4">
						<CustomerChoice
							value={values.customer}
							onChoose={(customer) => change({ customer })}
							error={errors.customerId}
						/>
						<DeliveryFields values={values} onChange={change} errors={errors} />
					</div>
				</Section>
				<Section title="Products">
					<div className="max-w-160">
						<CurrencyField
							value={values.currency}
							onChange={(currency) => change({ currency })}
							error={errors.currency}
						/>
					</div>
					{values.lines.length > 0 && (
						<OrderLinesField
							lines={values.lines}
							currency={values.currency}
							counted={new Map(last?.lines.map((line) => [line.productId, line]))}
							outdated={!fresh}
							onChange={(lines) => change({ lines })}
							onRemove={(product) => {
								change({ lines: values.lines.filter((line) => line.product !== product) });
								focus("lines");
							}}
							errors={errors}
						/>
					)}
					<div className="max-w-160">
						<ProductChoice
							name="lines"
							label="Add product"
							// The price in the catalog is not the one of an order in EUR.
							amount={values.currency === Currency.PLN ? "price" : null}
							onChoose={add}
							error={errors.lines}
						/>
					</div>
				</Section>
			</div>
			<div className="grid gap-4 border-t border-line pt-3.5">
				{refused.rest != null && (
					<ErrorAlert error={refused.rest}>
						{refused.rest instanceof ApiError && refused.rest.code === "order.key_already_used" && (
							<Link to="/orders">Go to orders</Link>
						)}
					</ErrorAlert>
				)}
				{preview.error != null && (
					<ErrorAlert error={preview.error}>
						<Button variant="outline" className="text-foreground" onClick={() => preview.refetch()}>
							Count again
						</Button>
					</ErrorAlert>
				)}
				{shown?.exchangeRate && (
					<p className="text-right text-sm text-muted-foreground">
						<ExchangeRateText value={shown.exchangeRate} />
					</p>
				)}
				<div className="flex flex-wrap items-center justify-end gap-x-6 gap-y-3">
					<p role="status" aria-busy={waiting && !preview.error} className="flex gap-4">
						<span className="text-muted-foreground">Net total</span>
						<strong className={waiting ? "opacity-60" : undefined}>
							{shown ? <MoneyText value={shown.netTotal} /> : "–"}
						</strong>
					</p>
					<SubmitButton saving={saving} disabled={waiting}>
						Create order
					</SubmitButton>
				</div>
			</div>
			<LeaveQuestion
				title="Discard this order?"
				isTyped={() => !saved.current && isTyped(values, given)}
			/>
		</form>
	);
}

const placeOrderErrors = (error: unknown, values: NewOrder) =>
	placeErrors(error, fieldsOf(values), { places: { "order.customer_inactive": "customerId" } });

/** Prices, stock and the total from the API, a moment after the person stops typing. */
function usePreview({ currency, lines }: Pick<NewOrder, "currency" | "lines">) {
	const complete = completeLines(lines);
	const wanted = JSON.stringify({ currency, lines: complete });
	const asked = usePaused(wanted);
	const preview = useQuery(orderPreviewQuery(JSON.parse(asked) as PreviewOrderRequest));
	/** Amounts in another currency than the chosen one would only mislead. */
	const last = preview.data?.netTotal.currency === currency ? preview.data : undefined;
	const all = lines.length > 0 && complete.length === lines.length;
	// With nothing to count there is nothing to wait for.
	const fresh =
		asked === wanted &&
		(complete.length === 0 || !(preview.isFetching || preview.isPlaceholderData));
	/** Only when it is about everything that is typed now. */
	const current = all && fresh ? last : undefined;
	return { preview, last, fresh, current, waiting: all && !current };
}
