import { ChevronLeft, ChevronRight } from "lucide-react";
import { PAGE_SIZE } from "#/api/page";
import { Button } from "#/components/ui/button";

type Props = {
	page: number | undefined;
	/** Rows on this page. */
	rows: number;
	hasMore: boolean;
	onPage: (page: number | undefined) => void;
};

/** The API does not count all rows, so there is no number of pages. */
export function Paging({ page = 1, rows, hasMore, onPage }: Props) {
	const before = (page - 1) * PAGE_SIZE;
	const open = (next: number) => onPage(next > 1 ? next : undefined);
	return (
		<nav aria-label="Pages" className="flex items-center gap-2 pt-2.5">
			<p role="status" className="mr-auto text-muted-foreground">
				<span className="sr-only">Rows </span>
				{before + 1}–{before + rows}
			</p>
			{/* A button that has just become unavailable keeps the focus. */}
			<Button
				variant="outline"
				disabled={page === 1}
				focusableWhenDisabled
				onClick={() => open(page - 1)}
			>
				<ChevronLeft aria-hidden />
				Previous
			</Button>
			<Button
				variant="outline"
				disabled={!hasMore}
				focusableWhenDisabled
				onClick={() => open(page + 1)}
			>
				Next
				<ChevronRight aria-hidden />
			</Button>
		</nav>
	);
}
