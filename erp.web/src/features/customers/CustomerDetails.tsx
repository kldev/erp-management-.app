import type { ReactNode } from "react";
import type { CustomerResponse } from "#/api/generated/models";
import { AddressText } from "#/components/AddressText";
import { DetailPart } from "#/components/DetailPart";
import { DetailRow } from "#/components/DetailRow";
import { Section } from "#/components/Section";
import { TaxNumberText } from "#/components/TaxNumberText";
import { type ConfirmAction, CustomerVatNumber } from "#/features/customers/CustomerVatNumber";
import { CUSTOMER_KIND_NAMES, type CustomerPart } from "#/texts/customers";

type Props = {
	customer: CustomerResponse;
	/** The button of each part, for people who may change it. */
	actions?: Record<CustomerPart, ReactNode>;
	/** The button that confirms the VAT number, for the same people. */
	confirmVatNumber?: ConfirmAction;
	children?: ReactNode;
};

/** The same for everybody, as plain text. */
export function CustomerDetails({ customer, actions, confirmVatNumber, children }: Props) {
	return (
		<Section title="Details">
			<div className="divide-y border-b">
				<DetailPart action={actions?.details}>
					<DetailRow name="Kind">{CUSTOMER_KIND_NAMES[customer.kind]}</DetailRow>
					<DetailRow name="Name">{customer.name}</DetailRow>
					<DetailRow name="Tax number">
						<TaxNumberText value={customer.taxNumber} />
					</DetailRow>
				</DetailPart>
				<CustomerVatNumber customer={customer} action={confirmVatNumber} />
				<DetailPart action={actions?.address}>
					<DetailRow name="Address">
						<AddressText value={customer.address} />
					</DetailRow>
				</DetailPart>
				<DetailPart action={actions?.email}>
					<DetailRow name="E-mail">{customer.email || "–"}</DetailRow>
				</DetailPart>
				<DetailPart action={actions?.phone}>
					<DetailRow name="Phone">{customer.phone || "–"}</DetailRow>
				</DetailPart>
			</div>
			{children}
		</Section>
	);
}
