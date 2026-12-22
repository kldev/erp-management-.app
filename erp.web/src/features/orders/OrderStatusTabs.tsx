import { Link } from "@tanstack/react-router";
import type { OrderStatus } from "#/api/generated/models";
import { ORDER_STATUS_NAMES } from "#/texts/orders";

const STATUSES = [undefined, ...(Object.keys(ORDER_STATUS_NAMES) as OrderStatus[])];

/** Links and not buttons, because each view has its own address. The other filters stay. */
export function OrderStatusTabs({ status }: { status: OrderStatus | undefined }) {
	return (
		<nav aria-label="Orders by status" className="overflow-x-auto border-b border-line">
			<ul className="flex min-w-max justify-between sm:justify-start sm:gap-2">
				{STATUSES.map((known) => (
					<li key={known ?? "all"}>
						<Link
							from="/orders"
							to="/orders"
							search={(filters) => ({ ...filters, status: known, page: undefined })}
							// By default "All" would be the current one next to every status.
							activeOptions={{ exact: true }}
							aria-current={known === status ? "page" : undefined}
							resetScroll={false}
							className="flex h-11 items-center border-b-3 border-transparent px-1.5 text-muted-foreground transition-colors hover:text-foreground focus-visible:-outline-offset-2 aria-[current=page]:border-primary aria-[current=page]:font-semibold aria-[current=page]:text-primary sm:h-10 sm:px-3"
						>
							{known ? ORDER_STATUS_NAMES[known] : "All"}
						</Link>
					</li>
				))}
			</ul>
		</nav>
	);
}
