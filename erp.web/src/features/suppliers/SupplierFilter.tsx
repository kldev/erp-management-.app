import { useQuery } from "@tanstack/react-query";
import { Button } from "#/components/ui/button";
import { useCan } from "#/features/auth/authQueries";
import { supplierQuery } from "#/features/suppliers/supplierQueries";

type Props = { id: string; onClear: () => void };

/** Comes from the page of a supplier, so there is no field to choose it here. */
export function SupplierFilter({ id, onClear }: Props) {
	// The warehouse sees purchases but not suppliers. The filter works also without the name.
	const enabled = useCan("suppliers.manage");
	const { data: supplier } = useQuery({ ...supplierQuery(id), enabled });
	return (
		<div className="flex flex-wrap items-center gap-x-4 gap-y-2">
			<p className="min-w-0 wrap-anywhere">
				Only purchases from <strong>{supplier?.name ?? "one supplier"}</strong>
			</p>
			<Button variant="outline" onClick={onClear}>
				Show all suppliers
			</Button>
		</div>
	);
}
