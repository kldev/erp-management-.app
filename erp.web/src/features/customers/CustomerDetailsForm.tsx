import { useSelector } from "@tanstack/react-form";
import { useEffect, useRef, useState } from "react";
import type { CustomerResponse } from "#/api/generated/models";
import { isStale } from "#/api/placeErrors";
import { ErrorAlert } from "#/components/ErrorAlert";
import { Section } from "#/components/Section";
import { SubmitButton } from "#/components/SubmitButton";
import {
	CustomerFields,
	placeCustomerErrors,
	useCustomerForm,
} from "#/features/customers/CustomerForm";
import type { CustomerPartProps } from "#/features/customers/CustomerPage";
import { useChangeCustomer } from "#/features/customers/customerQueries";
import type { CustomerValues } from "#/features/customers/schemas";

type Props = CustomerPartProps & { onTyping: (typed: boolean) => void };

export function CustomerDetailsForm({ customer, busy, onTyping, onSaved, onStale }: Props) {
	const { address, email, phone, version } = customer;
	const [first] = useState(customer);
	const change = useChangeCustomer(customer.id);
	const element = useRef<HTMLFormElement>(null);
	const refused = placeCustomerErrors(change.error);
	const values = toValues(customer, first);

	const form = useCustomerForm(element, values, async (details) => {
		try {
			const saved = await change.mutateAsync({ ...details, address, email, phone, version });
			onSaved({ ...details, address, email, phone }, saved.version);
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
			<form
				ref={element}
				noValidate
				className="grid gap-4"
				onSubmit={(event) => {
					event.preventDefault();
					form.handleSubmit();
				}}
			>
				<CustomerFields form={form} refused={refused.texts} />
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

/** The address and the contact change in windows of their own, which must not touch what is typed here. */
function toValues(customer: CustomerResponse, first: CustomerResponse): CustomerValues {
	const { kind, name, taxNumber } = customer;
	const { address, email, phone } = first;
	return {
		kind,
		name,
		// Ready for a person that turns out to be a company.
		taxNumber: taxNumber ?? { country: address.country, number: "" },
		address,
		email,
		phone,
	};
}
