import type { SupplierResponse } from "#/api/generated/models";
import type { FieldTexts } from "#/components/Field";
import { SearchChoice } from "#/components/SearchChoice";
import { TaxNumberText } from "#/components/TaxNumberText";
import { SEARCH_LENGTH } from "#/features/suppliers/schemas";
import { supplierChoiceQuery } from "#/features/suppliers/supplierQueries";

type Props = Omit<FieldTexts, "label"> & {
	value: SupplierResponse | null;
	onChoose: (supplier: SupplierResponse | null) => void;
};

export function SupplierChoice(props: Props) {
	return (
		<SearchChoice
			{...props}
			name="supplierId"
			label="Supplier"
			placeholder="Name, e-mail or tax number"
			maxLength={SEARCH_LENGTH}
			query={supplierChoiceQuery}
			nameOf={({ name }) => name}
		>
			{({ name, taxNumber, address }) => (
				<div className="grid">
					<span className="font-semibold wrap-anywhere">{name}</span>
					<span className="flex flex-wrap gap-x-3 text-sm text-muted-foreground">
						<TaxNumberText value={taxNumber} />
						<span className="wrap-anywhere">{address.city}</span>
					</span>
				</div>
			)}
		</SearchChoice>
	);
}
