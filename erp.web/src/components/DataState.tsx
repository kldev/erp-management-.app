import type { ReactNode } from "react";
import { ErrorAlert } from "#/components/ErrorAlert";
import { Button } from "#/components/ui/button";
import { Skeleton } from "#/components/ui/skeleton";

type Props<T> = {
	/** The part of a query this needs. */
	query: { data: T | undefined; error: unknown; refetch: () => unknown };
	isEmpty?: (data: T) => boolean;
	empty?: ReactNode;
	children: (data: T) => ReactNode;
};

/** Loading, an error, no data and data are four different things, and people must see which one it is. */
export function DataState<T>({ query, isEmpty, empty, children }: Props<T>) {
	if (query.error) {
		return (
			<ErrorAlert error={query.error}>
				<Button variant="outline" className="text-foreground" onClick={() => query.refetch()}>
					Try again
				</Button>
			</ErrorAlert>
		);
	}
	if (query.data === undefined) {
		return (
			<div role="status" className="grid gap-2">
				<span className="sr-only">Loading</span>
				<Skeleton className="h-10 bg-border" />
				<Skeleton className="h-10 bg-border" />
				<Skeleton className="h-10 bg-border" />
			</div>
		);
	}
	if (isEmpty?.(query.data)) {
		return (
			<div className="rounded-lg border border-dashed border-input px-4 py-10 text-center text-muted-foreground">
				{empty}
			</div>
		);
	}
	return children(query.data);
}
