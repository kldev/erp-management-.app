import { Link } from "@tanstack/react-router";

type Props = { id: string; number: string | null; buyerName: string };

/** A draft has no number, so a screen reader also hears whose it is. */
export function InvoiceLink({ id, number, buyerName }: Props) {
	return (
		<Link
			to="/invoices/$invoiceId"
			params={{ invoiceId: id }}
			className="font-semibold whitespace-nowrap text-primary hover:underline"
		>
			{number ?? (
				<>
					Draft<span className="sr-only">, {buyerName}</span>
				</>
			)}
		</Link>
	);
}
