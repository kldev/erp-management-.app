import type { ReactNode } from "react";
import type { CustomerResponse } from "#/api/generated/models";
import { AddressText } from "#/components/AddressText";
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
					<Row name="Kind">{CUSTOMER_KIND_NAMES[customer.kind]}</Row>
					<Row name="Name">{customer.name}</Row>
					<Row name="Tax number">
						<TaxNumberText value={customer.taxNumber} />
					</Row>
				</Part>
				<Part action={actions?.address}>
					<Row name="Address">
						<AddressText value={customer.address} />
					</Row>
				</Part>
				<Part action={actions?.email}>
					<Row name="E-mail">{customer.email || "–"}</Row>
				</Part>
				<Part action={actions?.phone}>
					<Row name="Phone">{customer.phone || "–"}</Row>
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

function Row({ name, children }: { name: string; children: ReactNode }) {
	return (
		<div className="grid gap-x-2 sm:grid-cols-[9rem_1fr]">
			<dt className="text-muted-foreground">{name}</dt>
			<dd className="min-w-0 wrap-anywhere">{children}</dd>
		</div>
	);
}
