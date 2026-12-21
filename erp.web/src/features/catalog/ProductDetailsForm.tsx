import { useSelector } from "@tanstack/react-form";
import { useQuery } from "@tanstack/react-query";
import { useEffect, useRef } from "react";
import type { CategoryResponse, ProductResponse } from "#/api/generated/models";
import { isStale } from "#/api/placeErrors";
import { ErrorAlert } from "#/components/ErrorAlert";
import { Section } from "#/components/Section";
import { SubmitButton } from "#/components/SubmitButton";
import { categoriesQuery, useChangeProduct } from "#/features/catalog/catalogQueries";
import { ProductFields, placeProductErrors, useProductForm } from "#/features/catalog/ProductForm";
import type { ProductPartProps } from "#/features/catalog/ProductPage";
import type { ProductValues } from "#/features/catalog/schemas";

type Props = ProductPartProps & { onTyping: (typed: boolean) => void };

export function ProductDetailsForm({ product, busy, onTyping, onSaved, onStale }: Props) {
	const { version } = product;
	const change = useChangeProduct(product.id);
	const categories = useQuery(categoriesQuery);
	const element = useRef<HTMLFormElement>(null);
	const refused = placeProductErrors(change.error);
	const values = toValues(product);

	const form = useProductForm(element, values, async (details) => {
		try {
			const saved = await change.mutateAsync({ ...details, version });
			onSaved(details, saved.version);
		} catch (error) {
			if (isStale(error)) {
				onStale();
			}
			throw error;
		}
	});

	const typed = useSelector(form.store, (state) => !state.isDefaultValue);
	useEffect(() => onTyping(typed), [typed, onTyping]);

	// Saved or loaded data takes the place of the typed text. Compared as a text, because a change of the status brings a
	// new object with the same details.
	const saved = JSON.stringify(values);
	useEffect(() => form.reset(JSON.parse(saved)), [form, saved]);

	return (
		<Section title="Details">
			{refused.rest != null && !isStale(refused.rest) && <ErrorAlert error={refused.rest} />}
			{categories.error && <ErrorAlert error={categories.error} />}
			<form
				ref={element}
				noValidate
				className="grid gap-4"
				onSubmit={(event) => {
					event.preventDefault();
					form.handleSubmit();
				}}
			>
				<ProductFields
					form={form}
					refused={refused.texts}
					categories={choices(categories.data, product)}
				/>
				<div className="flex items-center justify-end gap-3 border-t pt-2.5">
					<p role="status" className="font-medium text-delivered">
						{change.isSuccess && !typed && "Saved"}
					</p>
					<form.Subscribe selector={(state) => state.isSubmitting}>
						{(saving) => (
							<SubmitButton saving={saving} disabled={!typed || busy}>
								Save details
							</SubmitButton>
						)}
					</form.Subscribe>
				</div>
			</form>
		</Section>
	);
}

function toValues(product: ProductResponse): ProductValues {
	const { sku, name, description, categoryId, price, cost, vatCategory } = product;
	return {
		sku,
		name,
		description,
		categoryId,
		price: price.amount,
		cost: cost.amount,
		vatCategory,
		lowStockThreshold: String(product.lowStockThreshold),
	};
}

/** Active categories and the one the product already has, also before the list comes. */
function choices(categories: CategoryResponse[] = [], product: ProductResponse) {
	const { categoryId: id, categoryName: name, categoryActive: active } = product;
	return categories.some((category) => category.id === id)
		? categories.filter((category) => category.active || category.id === id)
		: [{ id, name, active }, ...categories.filter((category) => category.active)];
}
