import { Link } from "@tanstack/react-router";
import { useCan } from "#/features/auth/authQueries";

/** A link for those who may open the purchase, and only its number for the others. */
export function PurchaseLink({ id, number }: { id: string; number: string }) {
	const canOpen = useCan("purchases.read");
	return canOpen ? (
		<Link
			to="/purchases/$purchaseId"
			params={{ purchaseId: id }}
			className="font-semibold whitespace-nowrap text-primary hover:underline"
		>
			{number}
		</Link>
	) : (
		<span className="whitespace-nowrap">{number}</span>
	);
}
