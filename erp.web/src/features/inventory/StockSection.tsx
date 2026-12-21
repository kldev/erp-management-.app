import { TriangleAlert } from "lucide-react";
import type { ProductResponse } from "#/api/generated/models";
import { groupThousands } from "#/components/MoneyText";
import { Section } from "#/components/Section";
import { useCan } from "#/features/auth/authQueries";
import { AdjustStockDialog } from "#/features/inventory/AdjustStockDialog";

export function StockSection({ product }: { product: ProductResponse }) {
	const { stock, lowStock, lowStockThreshold } = product;
	const canAdjust = useCan("stock.adjust");
	return (
		<Section title="Stock">
			<div role="status" className="grid gap-1">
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
			{canAdjust && (
				<div className="justify-self-start">
					<AdjustStockDialog product={product} />
				</div>
			)}
		</Section>
	);
}
