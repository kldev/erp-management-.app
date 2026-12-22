import { Link } from "@tanstack/react-router";
import { useCan } from "#/features/auth/authQueries";

/** A link for those who may open the customer, and only a name for the others. */
export function CustomerName({ id, children }: { id: string; children: string }) {
	const canOpen = useCan("customers.read");
	return canOpen ? (
		<Link
			to="/customers/$customerId"
			params={{ customerId: id }}
			className="font-semibold text-primary hover:underline"
		>
			{children}
		</Link>
	) : (
		children
	);
}
