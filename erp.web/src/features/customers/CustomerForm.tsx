import { useForm } from "@tanstack/react-form";
import type { RefObject } from "react";
import type { CountryCode, CreateCustomerRequest } from "#/api/generated/models";
import { placeErrors } from "#/api/placeErrors";
import { CountryField } from "#/components/CountryField";
import { SelectField } from "#/components/SelectField";
import { TextField } from "#/components/TextField";
import { type CustomerValues, customerFormSchema } from "#/features/customers/schemas";
import { CUSTOMER_KIND_NAMES } from "#/texts/customers";

/** From top to bottom, so the first wrong one gets the focus. The API uses the same names. */
const FIELDS = [
	"kind",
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

export const placeCustomerErrors = (error: unknown) =>
	placeErrors(error, FIELDS, { places: { "customer.tax_number_taken": "taxNumber.number" } });

export function useCustomerForm(
	element: RefObject<HTMLFormElement | null>,
	defaultValues: CustomerValues,
	onSave: (customer: CreateCustomerRequest) => Promise<void>,
) {
	const focus = (name: string | undefined) =>
		element.current?.querySelector<HTMLElement>(`[name="${name}"]`)?.focus();
	return useForm({
		defaultValues,
		validators: { onSubmit: customerFormSchema },
		onSubmitInvalid: ({ formApi }) =>
			// A person has no field for the tax number, so nothing is known about it.
			focus(FIELDS.find((name) => formApi.getFieldMeta(name)?.isValid === false)),
		onSubmit: async ({ value }) => {
			try {
				await onSave(customerFormSchema.parse(value));
			} catch (error) {
				focus(placeCustomerErrors(error).first);
			}
		},
	});
}

export type CustomerFieldsProps = {
	form: ReturnType<typeof useCustomerForm>;
	/** Refusals of the API at the fields. */
	refused: Partial<Record<(typeof FIELDS)[number], string>>;
};

/** The kind, the name and the tax number. They go together, because only a company has a number. */
export function CustomerDetailsFields({ form, refused }: CustomerFieldsProps) {
	return (
		<>
			<form.Field name="kind">
				{({ state, handleChange }) => (
					<SelectField
						label="Kind"
						name="kind"
						options={KIND_OPTIONS}
						value={state.value}
						onChange={(event) => handleChange(event.target.value as CustomerValues["kind"])}
						error={state.meta.errors[0]?.message ?? refused.kind}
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
			<form.Subscribe selector={(state) => state.values.kind}>
				{(kind) =>
					kind === "company" && (
						<>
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
					)
				}
			</form.Subscribe>
		</>
	);
}

export function CustomerAddressFields({ form, refused }: CustomerFieldsProps) {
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

export function CustomerEmailField({ form, refused }: CustomerFieldsProps) {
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

export function CustomerPhoneField({ form, refused }: CustomerFieldsProps) {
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

const KIND_OPTIONS = Object.entries(CUSTOMER_KIND_NAMES).map(([value, name]) => ({ value, name }));
