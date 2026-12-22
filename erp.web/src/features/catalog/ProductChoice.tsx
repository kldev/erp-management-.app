import type { ProductResponse } from "#/api/generated/models";
import type { FieldTexts } from "#/components/Field";
import { groupThousands, MoneyText } from "#/components/MoneyText";
import { SearchChoice } from "#/components/SearchChoice";
import { productChoiceQuery } from "#/features/catalog/catalogQueries";
import { SEARCH_LENGTH } from "#/features/catalog/schemas";

type Props = FieldTexts & {
	name: string;
	/** Selling needs the price, and buying the cost. Nothing when neither would be of use. */
	amount?: "price" | "cost" | null;
	onChoose: (product: ProductResponse) => void;
};

/** Each choice is added to a document, so the field is ready for the next one. */
export function ProductChoice({ amount = "price", onChoose, ...texts }: Props) {
	return (
		<SearchChoice<ProductResponse>
			{...texts}
			placeholder="SKU or name"
			maxLength={SEARCH_LENGTH}
			value={null}
			onChoose={(product) => product && onChoose(product)}
			query={productChoiceQuery}
			nameOf={({ name }) => name}
		>
			{({ sku, name, stock, ...product }) => (
				<div className="grid">
					<span className="font-semibold wrap-anywhere">{name}</span>
					<span className="flex flex-wrap gap-x-3 text-sm text-muted-foreground">
						<span className="wrap-anywhere">{sku}</span>
						{amount && <MoneyText value={product[amount]} />}
						<span>{groupThousands(String(stock))} in stock</span>
					</span>
				</div>
			)}
		</SearchChoice>
	);
}
