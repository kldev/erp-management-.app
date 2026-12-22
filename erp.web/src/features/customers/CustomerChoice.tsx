import type { CustomerResponse } from "#/api/generated/models";
import type { FieldTexts } from "#/components/Field";
import { SearchChoice } from "#/components/SearchChoice";
import { TaxNumberText } from "#/components/TaxNumberText";
import { customerChoiceQuery } from "#/features/customers/customerQueries";
import { SEARCH_LENGTH } from "#/features/customers/schemas";

type Props = Omit<FieldTexts, "label"> & {
	value: CustomerResponse | null;
	onChoose: (customer: CustomerResponse | null) => void;
};

export function CustomerChoice(props: Props) {
	return (
		<SearchChoice
			{...props}
			name="customerId"
			label="Customer"
			placeholder="Name, e-mail or tax number"
			maxLength={SEARCH_LENGTH}
			query={customerChoiceQuery}
			nameOf={({ name }) => name}
		>
			{({ name, taxNumber, address }) => (
				<div className="grid">
					<span className="font-semibold wrap-anywhere">{name}</span>
					<span className="flex flex-wrap gap-x-3 text-sm text-muted-foreground">
						{taxNumber && <TaxNumberText value={taxNumber} />}
						<span className="wrap-anywhere">{address.city}</span>
					</span>
				</div>
			)}
		</SearchChoice>
	);
}
