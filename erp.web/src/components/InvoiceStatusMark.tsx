import { CircleCheck, CircleX, PencilLine, Send, TriangleAlert } from "lucide-react";
import type { InvoiceStatus } from "#/api/generated/models";
import { INVOICE_STATE_NAMES } from "#/texts/invoices";

const LOOKS = {
	draft: { icon: PencilLine, color: "text-pending" },
	sent: { icon: Send, color: "text-shipped" },
	overdue: { icon: TriangleAlert, color: "text-destructive" },
	paid: { icon: CircleCheck, color: "text-delivered" },
	cancelled: { icon: CircleX, color: "text-cancelled" },
} as const;

/** Only a sent invoice can be overdue, so the word takes the place of its status. */
export function InvoiceStatusMark({
	status,
	overdue,
}: {
	status: InvoiceStatus;
	overdue: boolean;
}) {
	const state = overdue ? "overdue" : status;
	const { icon: Icon, color } = LOOKS[state];
	return (
		<span className={`inline-flex items-center gap-1.5 font-semibold whitespace-nowrap ${color}`}>
			<Icon className="size-4" aria-hidden />
			{INVOICE_STATE_NAMES[state]}
		</span>
	);
}
