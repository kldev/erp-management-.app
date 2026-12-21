import { useForm } from "@tanstack/react-form";
import { PackageCheck } from "lucide-react";
import { useRef } from "react";
import { ApiError } from "#/api/ApiError";
import type { ProductResponse } from "#/api/generated/models";
import { placeErrors } from "#/api/placeErrors";
import { ErrorAlert } from "#/components/ErrorAlert";
import { DialogBody, DialogButtons, FormDialog } from "#/components/FormDialog";
import { groupThousands } from "#/components/MoneyText";
import { TextField } from "#/components/TextField";
import { Button } from "#/components/ui/button";
import { useAdjustStock } from "#/features/inventory/inventoryQueries";
import { adjustmentFormSchema, readChange } from "#/features/inventory/schemas";

/** From top to bottom, so the first wrong one gets the focus. */
const FIELDS = ["change", "reason"] as const;

const place = (error: unknown) =>
	placeErrors(error, FIELDS, { places: { "stock.not_enough": "change" } });

export function AdjustStockDialog({ product }: { product: ProductResponse }) {
	const adjust = useAdjustStock(product.id);
	return (
		<FormDialog
			trigger={
				<Button variant="outline">
					<PackageCheck aria-hidden />
					Adjust stock
				</Button>
			}
			title="Adjust stock"
			discardTitle="Discard the adjustment?"
			onOpen={adjust.reset}
		>
			{(close) => <AdjustStockForm stock={product.stock} adjust={adjust} onSaved={close} />}
		</FormDialog>
	);
}

type FormProps = {
	/** The newest known one. After a refusal it may be different than before. */
	stock: number;
	adjust: ReturnType<typeof useAdjustStock>;
	onSaved: () => void;
};

function AdjustStockForm({ stock, adjust, onSaved }: FormProps) {
	const element = useRef<HTMLFormElement>(null);
	const refused = place(adjust.error);
	const focus = (name: string | undefined) =>
		element.current?.querySelector<HTMLInputElement>(`[name="${name}"]`)?.focus();

	const form = useForm({
		defaultValues: { change: "", reason: "" },
		validators: { onSubmit: adjustmentFormSchema },
		onSubmitInvalid: ({ formApi }) =>
			focus(FIELDS.find((name) => !formApi.getFieldMeta(name)?.isValid)),
		onSubmit: async ({ value }) => {
			try {
				await adjust.mutateAsync(adjustmentFormSchema.parse(value));
				onSaved();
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
				{refused.rest != null && (
					<ErrorAlert error={refused.rest}>
						{!isRefusal(refused.rest) && (
							// Sent again, it would change the stock twice.
							<p>The stock may have been changed. Check the movements before you try again.</p>
						)}
					</ErrorAlert>
				)}
				<form.Field name="change">
					{(field) => (
						<TextField
							label="Change"
							name="change"
							autoComplete="off"
							className="text-right"
							hint={preview(stock, field.state.value)}
							value={field.state.value}
							onChange={(event) => field.handleChange(event.target.value)}
							error={field.state.meta.errors[0]?.message ?? refused.texts.change}
						/>
					)}
				</form.Field>
				<form.Field name="reason">
					{(field) => (
						<TextField
							label="Reason"
							name="reason"
							autoComplete="off"
							hint="Stays in the list of movements"
							value={field.state.value}
							onChange={(event) => field.handleChange(event.target.value)}
							error={field.state.meta.errors[0]?.message ?? refused.texts.reason}
						/>
					)}
				</form.Field>
			</DialogBody>
			<form.Subscribe selector={(state) => state.isSubmitting}>
				{(saving) => <DialogButtons saving={saving} submit="Adjust stock" />}
			</form.Subscribe>
		</form>
	);
}

/** A refusal says for sure that nothing has changed. */
function isRefusal(error: unknown) {
	return error instanceof ApiError && error.code !== undefined;
}

function preview(stock: number, typed: string) {
	const change = readChange(typed);
	return change
		? `Stock: ${pieces(stock)} → ${pieces(stock + change)}`
		: `Stock: ${pieces(stock)}. Type how many pieces came or went, e.g. 5 or -2.`;
}

const pieces = (count: number) => groupThousands(String(count)).replace("-", "−");
