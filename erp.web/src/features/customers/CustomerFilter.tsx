import { useQuery } from "@tanstack/react-query";
import { Button } from "#/components/ui/button";
import { customerQuery } from "#/features/customers/customerQueries";

type Props = {
	/** What the list shows, e.g. orders. */
	what: string;
	id: string;
	onClear: () => void;
};

/** Comes from the page of a customer, so there is no field to choose it here. */
export function CustomerFilter({ what, id, onClear }: Props) {
	// The filter works also when the name cannot be read.
	const { data: customer } = useQuery(customerQuery(id));
	return (
		<div className="flex flex-wrap items-center gap-x-4 gap-y-2">
			<p className="min-w-0 wrap-anywhere">
				Only {what} of <strong>{customer?.name ?? "one customer"}</strong>
			</p>
			<Button variant="outline" onClick={onClear}>
				Show all customers
			</Button>
		</div>
	);
}
