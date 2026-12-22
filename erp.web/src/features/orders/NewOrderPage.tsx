import { useQuery } from "@tanstack/react-query";
import { Link, useBlocker, useNavigate } from "@tanstack/react-router";
import { useEffect, useRef, useState } from "react";
import { ApiError } from "#/api/ApiError";
import type { CustomerResponse, OrderLineRequest, ProductResponse } from "#/api/generated/models";
import { placeErrors } from "#/api/placeErrors";
import { ConfirmDialog } from "#/components/ConfirmDialog";
import { ErrorAlert } from "#/components/ErrorAlert";
import { MoneyText } from "#/components/MoneyText";
import { Page } from "#/components/Page";
import { Section } from "#/components/Section";
import { SubmitButton } from "#/components/SubmitButton";
import { Button } from "#/components/ui/button";
import { Skeleton } from "#/components/ui/skeleton";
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
	newRequestKey,
	TOO_MANY_LINES,
	type TypedLine,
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
		delivery: "customer",
		address: { street: "", postalCode: "", city: "" },
		lines: [],
	});
	/** From the first try on, the errors follow what is typed. */
	const [tried, setTried] = useState(false);
	const [saving, setSaving] = useState(false);
	const [refusal, setRefusal] = useState<unknown>(null);
	const { form, focus } = useFocus();
	const { preview, fresh, waiting, current } = usePreview(values.lines);
	const saved = useRef(false);

	const typed = isTyped(values, given);
	const leaving = useBlocker({
		shouldBlockFn: () => typed && !saved.current,
		enableBeforeUnload: () => typed && !saved.current,
		withResolver: true,
	});

	const refused = placeOrderErrors(refusal, values);
	const errors: Partial<Record<string, string>> = {
		lines: values.lines.length > MAX_LINES ? TOO_MANY_LINES : undefined,
		...refused.texts,
		...(tried && checkNewOrder(values).errors),
	};
	/** The last total stays, but dimmed, until the next one comes. */
	const shown = waiting ? preview.data : current;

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
					{values.lines.length > 0 && (
						<OrderLinesField
							lines={values.lines}
							counted={new Map(preview.data?.lines.map((line) => [line.productId, line]))}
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
						<ProductChoice name="lines" label="Add product" onChoose={add} error={errors.lines} />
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
			<ConfirmDialog
				open={leaving.status === "blocked"}
				title="Discard this order?"
				keep="Keep editing"
				confirm="Discard"
				onKeep={() => leaving.reset?.()}
				onConfirm={() => leaving.proceed?.()}
			>
				What you have typed will be lost.
			</ConfirmDialog>
		</form>
	);
}

const placeOrderErrors = (error: unknown, values: NewOrder) =>
	placeErrors(error, fieldsOf(values), { places: { "order.customer_inactive": "customerId" } });

/** Prices, stock and the total from the API, a moment after the person stops typing. */
function usePreview(lines: TypedLine[]) {
	const complete = completeLines(lines);
	const wanted = JSON.stringify(complete);
	const asked = usePaused(wanted);
	const preview = useQuery(orderPreviewQuery(JSON.parse(asked) as OrderLineRequest[]));
	const all = lines.length > 0 && complete.length === lines.length;
	// With nothing to count there is nothing to wait for.
	const fresh =
		asked === wanted &&
		(complete.length === 0 || !(preview.isFetching || preview.isPlaceholderData));
	/** Only when it is about everything that is typed now. */
	const current = all && fresh ? preview.data : undefined;
	return { preview, fresh, current, waiting: all && !current };
}

/** Moves the focus to a field by its name, after the page has shown it. */
function useFocus() {
	const form = useRef<HTMLFormElement>(null);
	const [wanted, setWanted] = useState<{ name: string }>();
	useEffect(() => {
		if (wanted) {
			const field = form.current?.querySelector<HTMLInputElement>(
				`[name="${wanted.name}"]:not(:disabled)`,
			);
			field?.focus();
			// A new number replaces the old one.
			if (field?.type !== "radio") {
				field?.select();
			}
		}
	}, [wanted]);
	return { form, focus: (name: string | undefined) => setWanted(name ? { name } : undefined) };
}
