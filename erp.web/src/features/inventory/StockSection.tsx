import { TriangleAlert } from "lucide-react";
import type { ProductResponse } from "#/api/generated/models";
import { groupThousands } from "#/components/MoneyText";
import { Section } from "#/components/Section";

export function StockSection({ product }: { product: ProductResponse }) {
	const { stock, lowStock, lowStockThreshold } = product;
	return (
		<Section title="Stock">
			<div className="grid gap-1">
				<p>
					<span className="text-3xl font-semibold">{groupThousands(String(stock))}</span>{" "}
					<span className="text-muted-foreground">{stock === 1 ? "piece" : "pieces"}</span>
				</p>
				{lowStock && (
					<p className="flex items-center gap-1.5 font-semibold text-pending">
						<TriangleAlert className="size-4 shrink-0" aria-hidden />
						Low stock: {groupThousands(String(lowStockThreshold))} or fewer
					</p>
				)}
			</div>
		</Section>
	);
}
