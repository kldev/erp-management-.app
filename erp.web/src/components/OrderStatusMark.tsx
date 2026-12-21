import { CircleCheck, CircleX, Clock, Truck } from "lucide-react";
import type { OrderStatus } from "#/api/generated/models";
import { ORDER_STATUS_NAMES } from "#/texts/orders";

const LOOKS = {
	pending: { icon: Clock, color: "text-pending" },
	shipped: { icon: Truck, color: "text-shipped" },
	delivered: { icon: CircleCheck, color: "text-delivered" },
	cancelled: { icon: CircleX, color: "text-cancelled" },
} as const;

export function OrderStatusMark({ status }: { status: OrderStatus }) {
	const { icon: Icon, color } = LOOKS[status];
	return (
		<span className={`inline-flex items-center gap-1.5 font-semibold whitespace-nowrap ${color}`}>
			<Icon className="size-4" aria-hidden />
			{ORDER_STATUS_NAMES[status]}
		</span>
	);
}
