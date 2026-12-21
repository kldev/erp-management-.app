import type { ReactNode } from "react";
import type { CustomerResponse } from "#/api/generated/models";
import { AddressText } from "#/components/AddressText";
import { DetailRow } from "#/components/DetailRow";
import { Section } from "#/components/Section";
import { TaxNumberText } from "#/components/TaxNumberText";
import { CUSTOMER_KIND_NAMES, type CustomerPart } from "#/texts/customers";

type Props = {
	customer: CustomerResponse;
	/** The button of each part, for people who may change it. */
	actions?: Record<CustomerPart, ReactNode>;
	children?: ReactNode;
};

/** The same for everybody, as plain text. */
export function CustomerDetails({ customer, actions, children }: Props) {
	return (
		<Section title="Details">
			<div className="divide-y border-b">
				<Part action={actions?.details}>
					<DetailRow name="Kind">{CUSTOMER_KIND_NAMES[customer.kind]}</DetailRow>
					<DetailRow name="Name">{customer.name}</DetailRow>
					<DetailRow name="Tax number">
						<TaxNumberText value={customer.taxNumber} />
					</DetailRow>
				</Part>
				<Part action={actions?.address}>
					<DetailRow name="Address">
						<AddressText value={customer.address} />
					</DetailRow>
				</Part>
				<Part action={actions?.email}>
					<DetailRow name="E-mail">{customer.email || "–"}</DetailRow>
				</Part>
				<Part action={actions?.phone}>
					<DetailRow name="Phone">{customer.phone || "–"}</DetailRow>
				</Part>
			</div>
			{children}
		</Section>
	);
}

/** On a phone the button is below the data. */
function Part({ action, children }: { action: ReactNode; children: ReactNode }) {
	return (
		<div className="grid gap-2 py-2.5 sm:flex sm:items-start sm:justify-between">
			<dl className="grid min-w-0 gap-2">{children}</dl>
			{action}
		</div>
	);
}
