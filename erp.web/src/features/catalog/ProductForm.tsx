import { useForm } from "@tanstack/react-form";
import type { RefObject } from "react";
import type { CategoryResponse, CreateProductRequest } from "#/api/generated/models";
import { placeErrors } from "#/api/placeErrors";
import { MoneyField } from "#/components/MoneyField";
import { SelectField } from "#/components/SelectField";
import { TextAreaField } from "#/components/TextAreaField";
import { TextField } from "#/components/TextField";
import { type ProductValues, productFormSchema } from "#/features/catalog/schemas";
import { VAT_CATEGORY_NAMES } from "#/texts/catalog";

/** From top to bottom, so the first wrong one gets the focus. */
const FIELDS = [
	"sku",
	"name",
	"description",
	"categoryId",
	"price",
	"cost",
	"vatCategory",
	"lowStockThreshold",
] as const;

export const placeProductErrors = (error: unknown) =>
	placeErrors(error, FIELDS, {
		places: { "product.sku_taken": "sku", "product.category_inactive": "categoryId" },
	});

export function useProductForm(
	element: RefObject<HTMLFormElement | null>,
	defaultValues: ProductValues,
	onSave: (product: CreateProductRequest) => Promise<void>,
) {
	const focus = (name: string | undefined) =>
		element.current?.querySelector<HTMLElement>(`[name="${name}"]`)?.focus();
	return useForm({
		defaultValues,
		validators: { onSubmit: productFormSchema },
		onSubmitInvalid: ({ formApi }) =>
			focus(FIELDS.find((name) => !formApi.getFieldMeta(name)?.isValid)),
		onSubmit: async ({ value }) => {
			try {
				await onSave(productFormSchema.parse(value));
			} catch (error) {
				focus(placeProductErrors(error).first);
			}
		},
	});
}

type Props = {
	form: ReturnType<typeof useProductForm>;
	/** Refusals of the API at the fields. */
	refused: Partial<Record<keyof ProductValues, string>>;
	/** The ones that may be chosen. */
	categories: Pick<CategoryResponse, "id" | "name" | "active">[];
};

export function ProductFields({ form, refused, categories }: Props) {
	return (
		<>
			<form.Field name="sku">
				{({ state, handleChange }) => (
					<TextField
						label="SKU"
						name="sku"
						hint="Letters without accents, digits and - _ . /"
						autoComplete="off"
						spellCheck={false}
						value={state.value}
						onChange={(event) => handleChange(event.target.value)}
						error={state.meta.errors[0]?.message ?? refused.sku}
					/>
				)}
			</form.Field>
			<form.Field name="name">
				{({ state, handleChange }) => (
					<TextField
						label="Name"
						name="name"
						hint="Shown on documents"
						autoComplete="off"
						value={state.value}
						onChange={(event) => handleChange(event.target.value)}
						error={state.meta.errors[0]?.message ?? refused.name}
					/>
				)}
			</form.Field>
			<form.Field name="description">
				{({ state, handleChange }) => (
					<TextAreaField
						label="Description"
						name="description"
						hint="Optional, only for employees"
						value={state.value}
						onChange={(event) => handleChange(event.target.value)}
						error={state.meta.errors[0]?.message ?? refused.description}
					/>
				)}
			</form.Field>
			<form.Field name="categoryId">
				{({ state, handleChange }) => (
					<SelectField
						label="Category"
						name="categoryId"
						placeholder="Choose a category"
						options={categories.map(({ id, name, active }) => ({
							value: id,
							name: active ? name : `${name} (inactive)`,
						}))}
						value={state.value}
						onChange={(event) => handleChange(event.target.value)}
						error={state.meta.errors[0]?.message ?? refused.categoryId}
					/>
				)}
			</form.Field>
			<form.Field name="price">
				{({ state, handleChange }) => (
					<MoneyField
						label="Price"
						name="price"
						hint="Net, for one piece. At most two decimal places."
						currency="PLN"
						value={state.value}
						onChange={(event) => handleChange(event.target.value)}
						error={state.meta.errors[0]?.message ?? refused.price}
					/>
				)}
			</form.Field>
			<form.Field name="cost">
				{({ state, handleChange }) => (
					<MoneyField
						label="Cost"
						name="cost"
						hint="Approximate purchase cost, also net, for one piece"
						currency="PLN"
						value={state.value}
						onChange={(event) => handleChange(event.target.value)}
						error={state.meta.errors[0]?.message ?? refused.cost}
					/>
				)}
			</form.Field>
			<form.Field name="vatCategory">
				{({ state, handleChange }) => (
					<SelectField
						label="VAT"
						name="vatCategory"
						options={VAT_OPTIONS}
						value={state.value}
						onChange={(event) => handleChange(event.target.value as ProductValues["vatCategory"])}
						error={state.meta.errors[0]?.message ?? refused.vatCategory}
					/>
				)}
			</form.Field>
			<form.Field name="lowStockThreshold">
				{({ state, handleChange }) => (
					<TextField
						label="Low stock"
						name="lowStockThreshold"
						hint="Warns when this many pieces or fewer are left. 0 turns it off."
						inputMode="numeric"
						autoComplete="off"
						className="text-right"
						value={state.value}
						onChange={(event) => handleChange(event.target.value)}
						error={state.meta.errors[0]?.message ?? refused.lowStockThreshold}
					/>
				)}
			</form.Field>
		</>
	);
}

const VAT_OPTIONS = Object.entries(VAT_CATEGORY_NAMES).map(([value, name]) => ({ value, name }));
