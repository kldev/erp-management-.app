import { Link } from "@tanstack/react-router";

export function OrderLink({ id, number }: { id: string; number: string }) {
	return (
		<Link
			to="/orders/$orderId"
			params={{ orderId: id }}
			className="font-semibold whitespace-nowrap text-primary hover:underline"
		>
			{number}
		</Link>
	);
}
