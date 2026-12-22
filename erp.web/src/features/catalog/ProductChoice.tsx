import type { ProductResponse } from "#/api/generated/models";
import type { FieldTexts } from "#/components/Field";
import { groupThousands, MoneyText } from "#/components/MoneyText";
import { SearchChoice } from "#/components/SearchChoice";
import { productChoiceQuery } from "#/features/catalog/catalogQueries";
import { SEARCH_LENGTH } from "#/features/catalog/schemas";

type Props = FieldTexts & { name: string; onChoose: (product: ProductResponse) => void };

/** Each choice is added to a document, so the field is ready for the next one. */
export function ProductChoice({ onChoose, ...texts }: Props) {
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
			{({ sku, name, price, stock }) => (
				<div className="grid">
					<span className="font-semibold wrap-anywhere">{name}</span>
					<span className="flex flex-wrap gap-x-3 text-sm text-muted-foreground">
						<span className="wrap-anywhere">{sku}</span>
						<MoneyText value={price} />
						<span>{groupThousands(String(stock))} in stock</span>
					</span>
				</div>
			)}
		</SearchChoice>
	);
}
