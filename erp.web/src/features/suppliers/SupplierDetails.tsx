import type { ReactNode } from "react";
import type { SupplierResponse } from "#/api/generated/models";
import { AddressText } from "#/components/AddressText";
import { DetailPart } from "#/components/DetailPart";
import { DetailRow } from "#/components/DetailRow";
import { Section } from "#/components/Section";
import { TaxNumberText } from "#/components/TaxNumberText";
import type { SupplierPart } from "#/texts/suppliers";

type Props = {
	supplier: SupplierResponse;
	/** The button of each part. */
	actions: Record<SupplierPart, ReactNode>;
	children?: ReactNode;
};

export function SupplierDetails({ supplier, actions, children }: Props) {
	return (
		<Section title="Details">
			<div className="divide-y border-b">
				<DetailPart action={actions.details}>
					<DetailRow name="Name">{supplier.name}</DetailRow>
					<DetailRow name="Tax number">
						<TaxNumberText value={supplier.taxNumber} />
					</DetailRow>
				</DetailPart>
				<DetailPart action={actions.address}>
					<DetailRow name="Address">
						<AddressText value={supplier.address} />
					</DetailRow>
				</DetailPart>
				<DetailPart action={actions.email}>
					<DetailRow name="E-mail">{supplier.email || "–"}</DetailRow>
				</DetailPart>
				<DetailPart action={actions.phone}>
					<DetailRow name="Phone">{supplier.phone || "–"}</DetailRow>
				</DetailPart>
			</div>
			{children}
		</Section>
	);
}
