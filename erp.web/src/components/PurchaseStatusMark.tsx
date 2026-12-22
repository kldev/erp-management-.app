import { BadgeCheck, CircleX, PackageCheck, PencilLine, Send } from "lucide-react";
import type { PurchaseOrderStatus } from "#/api/generated/models";
import { PURCHASE_STATUS_NAMES } from "#/texts/purchases";

const LOOKS = {
	draft: { icon: PencilLine, color: "text-pending" },
	submitted: { icon: Send, color: "text-shipped" },
	approved: { icon: BadgeCheck, color: "text-shipped" },
	received: { icon: PackageCheck, color: "text-delivered" },
	cancelled: { icon: CircleX, color: "text-cancelled" },
} as const;

export function PurchaseStatusMark({ status }: { status: PurchaseOrderStatus }) {
	const { icon: Icon, color } = LOOKS[status];
	return (
		<span className={`inline-flex items-center gap-1.5 font-semibold whitespace-nowrap ${color}`}>
			<Icon className="size-4" aria-hidden />
			{PURCHASE_STATUS_NAMES[status]}
		</span>
	);
}
