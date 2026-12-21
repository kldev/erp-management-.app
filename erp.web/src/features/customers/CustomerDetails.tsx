import type { ReactNode } from "react";
import type { CustomerResponse } from "#/api/generated/models";
import { AddressText } from "#/components/AddressText";
import { Section } from "#/components/Section";
import { TaxNumberText } from "#/components/TaxNumberText";
import { CUSTOMER_KIND_NAMES } from "#/texts/customers";

/** For people who may only read: the same data as in the form, as plain text. */
export function CustomerDetails({ customer }: { customer: CustomerResponse }) {
	const rows: [string, ReactNode][] = [
		["Kind", CUSTOMER_KIND_NAMES[customer.kind]],
		["Name", customer.name],
		["Tax number", <TaxNumberText key="tax" value={customer.taxNumber} />],
		["Address", <AddressText key="address" value={customer.address} />],
		["E-mail", customer.email || "–"],
		["Phone", customer.phone || "–"],
	];
	return (
		<div className="max-w-160">
			<Section title="Details">
				<dl className="divide-y border-b">
					{rows.map(([name, value]) => (
						<div key={name} className="grid gap-x-2 py-2 sm:grid-cols-[9rem_1fr]">
							<dt className="text-muted-foreground">{name}</dt>
							<dd className="wrap-anywhere">{value}</dd>
						</div>
					))}
				</dl>
			</Section>
		</div>
	);
}
