import { Link } from "@tanstack/react-router";
import { useCan } from "#/features/auth/authQueries";

/** A link for those who may open the supplier, and only a name for the warehouse. */
export function SupplierName({ id, children }: { id: string; children: string }) {
	const canOpen = useCan("suppliers.manage");
	return canOpen ? (
		<Link
			to="/suppliers/$supplierId"
			params={{ supplierId: id }}
			className="font-semibold text-primary hover:underline"
		>
			{children}
		</Link>
	) : (
		children
	);
}
