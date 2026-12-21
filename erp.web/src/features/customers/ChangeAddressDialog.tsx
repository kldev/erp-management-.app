import { useForm, useSelector } from "@tanstack/react-form";
import { useRef } from "react";
import { isStale, placeErrors } from "#/api/placeErrors";
import { CountryField } from "#/components/CountryField";
import { TextField } from "#/components/TextField";
import {
	ChangeCustomerDialog,
	ChangeCustomerForm,
} from "#/features/customers/ChangeCustomerDialog";
import { ADDRESS_FIELDS, ADDRESS_PARTS } from "#/features/customers/CustomerForm";
import type { ChangeProps } from "#/features/customers/CustomerParts";
import { useChangeCustomerAddress } from "#/features/customers/customerQueries";
import { addressFormSchema } from "#/features/customers/schemas";
import { useOpenedCustomer } from "#/features/customers/useOpenedCustomer";
import { CUSTOMER_PART_NAMES } from "#/texts/customers";

/** From top to bottom, so the first wrong one gets the focus. */
const FIELDS = ["address.street", "address.postalCode", "address.city", "address.country"] as const;

/** The country of the tax number stays, because the number is already there. */
export function ChangeAddressDialog({ busy, onOpen, ...props }: ChangeProps) {
	const change = useChangeCustomerAddress(props.customer.id);
	return (
		<ChangeCustomerDialog
			name={CUSTOMER_PART_NAMES.address}
			busy={busy}
			onOpen={() => {
				change.reset();
				onOpen();
			}}
		>
			{(close) => (
				<AddressForm
					{...props}
					change={change}
					onSaved={(saved, version) => {
						close();
						props.onSaved(saved, version);
					}}
				/>
			)}
		</ChangeCustomerDialog>
	);
}

type FormProps = Omit<ChangeProps, "busy" | "onOpen"> & {
	change: ReturnType<typeof useChangeCustomerAddress>;
};

function AddressForm({ customer, change, onSaved, onRead }: FormProps) {
	const element = useRef<HTMLFormElement>(null);
	const { opened, stale, loading, load, onStale } = useOpenedCustomer(customer, onRead);
	const refused = placeErrors(change.error, FIELDS);
	const focus = (name: string | undefined) =>
		element.current?.querySelector<HTMLElement>(`[name="${name}"]`)?.focus();

	const form = useForm({
		defaultValues: { address: opened.address },
		validators: { onSubmit: addressFormSchema },
		onSubmitInvalid: ({ formApi }) =>
			focus(FIELDS.find((name) => formApi.getFieldMeta(name)?.isValid === false)),
		onSubmit: async ({ value }) => {
			const { address } = addressFormSchema.parse(value);
			try {
				const { version } = await change.mutateAsync({ address, version: opened.version });
				onSaved({ address }, version);
			} catch (error) {
				if (isStale(error)) {
					onStale();
				} else {
					focus(placeErrors(error, FIELDS).first);
				}
			}
		},
	});

	return (
		<ChangeCustomerForm
			element={element}
			stale={stale}
			loading={loading}
			error={refused.rest}
			saving={useSelector(form.store, (state) => state.isSubmitting)}
			onSubmit={form.handleSubmit}
			onLoad={async () => {
				const newest = await load();
				if (newest) {
					form.reset({ address: newest.address });
					focus(FIELDS[0]);
				}
			}}
		>
			{ADDRESS_PARTS.map((part) => (
				<form.Field key={part} name={`address.${part}`}>
					{({ state, handleChange }) => (
						<TextField
							{...ADDRESS_FIELDS[part]}
							name={`address.${part}`}
							autoComplete="off"
							value={state.value}
							onChange={(event) => handleChange(event.target.value)}
							error={state.meta.errors[0]?.message ?? refused.texts[`address.${part}`]}
						/>
					)}
				</form.Field>
			))}
			<form.Field name="address.country">
				{({ state, handleChange }) => (
					<CountryField
						label="Country"
						name="address.country"
						value={state.value}
						onChange={handleChange}
						error={state.meta.errors[0]?.message ?? refused.texts["address.country"]}
					/>
				)}
			</form.Field>
		</ChangeCustomerForm>
	);
}
