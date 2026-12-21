import { TriangleAlert } from "lucide-react";
import { groupThousands } from "#/components/MoneyText";

/** The mark comes before the number, so the numbers in a column stay one under another. */
export function StockText({ stock, low }: { stock: number; low: boolean }) {
	return (
		<span className="inline-flex items-center gap-2.5 whitespace-nowrap">
			{low && (
				<span className="inline-flex items-center gap-1 font-semibold text-pending">
					<TriangleAlert className="size-4" aria-hidden />
					Low
				</span>
			)}
			<span>{groupThousands(String(stock))}</span>
		</span>
	);
}
