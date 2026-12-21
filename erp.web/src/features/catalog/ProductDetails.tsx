import type { ReactNode } from "react";
import type { ProductResponse } from "#/api/generated/models";
import { MoneyText } from "#/components/MoneyText";
import { Section } from "#/components/Section";
import { VAT_CATEGORY_NAMES } from "#/texts/catalog";

/** For people who may only read: the same data as in the form, as plain text. */
export function ProductDetails({ product }: { product: ProductResponse }) {
	const rows: [string, ReactNode][] = [
		["SKU", product.sku],
		["Name", product.name],
		["Description", product.description || "–"],
		[
			"Category",
			product.categoryActive ? product.categoryName : `${product.categoryName} (inactive)`,
		],
		["Price", <MoneyText key="price" value={product.price} />],
		["Cost", <MoneyText key="cost" value={product.cost} />],
		["VAT", VAT_CATEGORY_NAMES[product.vatCategory]],
		["Low stock", product.lowStockThreshold > 0 ? product.lowStockThreshold : "Off"],
	];
	return (
		<div className="max-w-160">
			<Section title="Details">
				<dl className="divide-y border-b">
					{rows.map(([name, value]) => (
						<div key={name} className="grid gap-x-2 py-2 sm:grid-cols-[9rem_1fr]">
							<dt className="text-muted-foreground">{name}</dt>
							<dd className="wrap-anywhere whitespace-pre-line">{value}</dd>
						</div>
					))}
				</dl>
				<p className="text-muted-foreground">Prices and costs are net, for one piece.</p>
			</Section>
		</div>
	);
}
