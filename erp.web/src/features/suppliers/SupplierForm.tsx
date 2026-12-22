import { useForm } from "@tanstack/react-form";
import type { RefObject } from "react";
import type { CountryCode, CreateSupplierRequest } from "#/api/generated/models";
import { placeErrors } from "#/api/placeErrors";
import { CountryField } from "#/components/CountryField";
import { TextField } from "#/components/TextField";
import { type SupplierValues, supplierFormSchema } from "#/features/suppliers/schemas";

/** From top to bottom, so the first wrong one gets the focus. The API uses the same names. */
const FIELDS = [
	"name",
	"taxNumber.country",
	"taxNumber.number",
	"address.street",
	"address.postalCode",
	"address.city",
	"address.country",
	"email",
	"phone",
] as const;

export const placeSupplierErrors = (error: unknown) =>
	placeErrors(error, FIELDS, { places: { "supplier.tax_number_taken": "taxNumber.number" } });

export function useSupplierForm(
	element: RefObject<HTMLFormElement | null>,
	defaultValues: SupplierValues,
	onSave: (supplier: CreateSupplierRequest) => Promise<void>,
) {
	const focus = (name: string | undefined) =>
		element.current?.querySelector<HTMLElement>(`[name="${name}"]`)?.focus();
	return useForm({
		defaultValues,
		validators: { onSubmit: supplierFormSchema },
		onSubmitInvalid: ({ formApi }) =>
			focus(FIELDS.find((name) => formApi.getFieldMeta(name)?.isValid === false)),
		onSubmit: async ({ value }) => {
			try {
				await onSave(supplierFormSchema.parse(value));
			} catch (error) {
				focus(placeSupplierErrors(error).first);
			}
		},
	});
}

export type SupplierFieldsProps = {
	form: ReturnType<typeof useSupplierForm>;
	/** Refusals of the API at the fields. */
	refused: Partial<Record<(typeof FIELDS)[number], string>>;
};

/** Both say which company it is, so they change together. */
export function SupplierDetailsFields({ form, refused }: SupplierFieldsProps) {
	return (
		<>
			<form.Field name="name">
				{({ state, handleChange }) => (
					<TextField
						label="Name"
						name="name"
						hint="Shown on purchases"
						autoComplete="off"
						value={state.value}
						onChange={(event) => handleChange(event.target.value)}
						error={state.meta.errors[0]?.message ?? refused.name}
					/>
				)}
			</form.Field>
			<form.Field name="taxNumber.country">
				{({ state, handleChange }) => (
					<CountryField
						label="Tax country"
						name="taxNumber.country"
						value={state.value}
						onChange={handleChange}
						error={state.meta.errors[0]?.message ?? refused["taxNumber.country"]}
					/>
				)}
			</form.Field>
			<form.Field name="taxNumber.number">
				{({ state, handleChange }) => (
					<TextField
						label="Tax number"
						name="taxNumber.number"
						hint="Spaces, dashes and the country prefix do not matter"
						autoComplete="off"
						spellCheck={false}
						value={state.value}
						onChange={(event) => handleChange(event.target.value)}
						error={state.meta.errors[0]?.message ?? refused["taxNumber.number"]}
					/>
				)}
			</form.Field>
		</>
	);
}

export function SupplierAddressFields({ form, refused }: SupplierFieldsProps) {
	/** Most companies have the tax number of the country of their address. A number already typed keeps its own. */
	const changeCountry = (country: CountryCode) => {
		const { address, taxNumber } = form.state.values;
		if (!taxNumber.number.trim() && taxNumber.country === address.country) {
			form.setFieldValue("taxNumber.country", country);
		}
		form.setFieldValue("address.country", country);
	};

	return (
		<>
			<form.Field name="address.street">
				{({ state, handleChange }) => (
					<TextField
						label="Street"
						name="address.street"
						hint="With the number of the building"
						autoComplete="off"
						value={state.value}
						onChange={(event) => handleChange(event.target.value)}
						error={state.meta.errors[0]?.message ?? refused["address.street"]}
					/>
				)}
			</form.Field>
			<form.Field name="address.postalCode">
				{({ state, handleChange }) => (
					<TextField
						label="Postal code"
						name="address.postalCode"
						autoComplete="off"
						value={state.value}
						onChange={(event) => handleChange(event.target.value)}
						error={state.meta.errors[0]?.message ?? refused["address.postalCode"]}
					/>
				)}
			</form.Field>
			<form.Field name="address.city">
				{({ state, handleChange }) => (
					<TextField
						label="City"
						name="address.city"
						autoComplete="off"
						value={state.value}
						onChange={(event) => handleChange(event.target.value)}
						error={state.meta.errors[0]?.message ?? refused["address.city"]}
					/>
				)}
			</form.Field>
			<form.Field name="address.country">
				{({ state }) => (
					<CountryField
						label="Country"
						name="address.country"
						value={state.value}
						onChange={changeCountry}
						error={state.meta.errors[0]?.message ?? refused["address.country"]}
					/>
				)}
			</form.Field>
		</>
	);
}

export function SupplierEmailField({ form, refused }: SupplierFieldsProps) {
	return (
		<form.Field name="email">
			{({ state, handleChange }) => (
				<TextField
					label="E-mail"
					name="email"
					hint="Optional"
					inputMode="email"
					autoComplete="off"
					spellCheck={false}
					value={state.value}
					onChange={(event) => handleChange(event.target.value)}
					error={state.meta.errors[0]?.message ?? refused.email}
				/>
			)}
		</form.Field>
	);
}

export function SupplierPhoneField({ form, refused }: SupplierFieldsProps) {
	return (
		<form.Field name="phone">
			{({ state, handleChange }) => (
				<TextField
					label="Phone"
					name="phone"
					hint="Optional. Digits, spaces and + - ( )"
					inputMode="tel"
					autoComplete="off"
					value={state.value}
					onChange={(event) => handleChange(event.target.value)}
					error={state.meta.errors[0]?.message ?? refused.phone}
				/>
			)}
		</form.Field>
	);
}
