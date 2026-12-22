import { useQueryClient } from "@tanstack/react-query";
import { CircleAlert } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { MoneyText } from "#/components/MoneyText";
import { SuccessAlert } from "#/components/SuccessAlert";
import { Alert, AlertTitle } from "#/components/ui/alert";
import { type CreatedOrder, createdOrderKey } from "#/features/orders/orderQueries";

/** Shown once, to the person who has just saved the order. The form that had the focus is gone, so it takes it. */
export function CreatedNotice({ id }: { id: string }) {
	const queryClient = useQueryClient();
	const [created] = useState(() => queryClient.getQueryData<CreatedOrder>(createdOrderKey(id)));
	const notice = useRef<HTMLDivElement>(null);
	useEffect(() => {
		notice.current?.focus();
		queryClient.removeQueries({ queryKey: createdOrderKey(id) });
	}, [queryClient, id]);
	if (!created) {
		return null;
	}
	const { number, netTotal, expected } = created;
	return (
		<div ref={notice} tabIndex={-1} className="max-w-268">
			{netTotal.amount === expected.amount && netTotal.currency === expected.currency ? (
				<SuccessAlert>Order {number} created</SuccessAlert>
			) : (
				<Alert className="border-now/50 bg-now-soft px-4 py-3">
					<CircleAlert className="text-pending" aria-hidden />
					<AlertTitle>
						<strong>Prices changed while you were ordering.</strong> Order {number} was created for{" "}
						<MoneyText value={netTotal} /> instead of <MoneyText value={expected} />.
					</AlertTitle>
				</Alert>
			)}
		</div>
	);
}
