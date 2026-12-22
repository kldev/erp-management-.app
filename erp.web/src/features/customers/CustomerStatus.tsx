import { CircleCheck, CircleMinus, LoaderCircle } from "lucide-react";
import type { CustomerResponse } from "#/api/generated/models";
import { isStale } from "#/api/placeErrors";
import { ActiveMark } from "#/components/ActiveMark";
import { ErrorAlert } from "#/components/ErrorAlert";
import { Section } from "#/components/Section";
import { Button } from "#/components/ui/button";
import { useChangeCustomerActive } from "#/features/customers/customerQueries";

type Props = {
	customer: CustomerResponse;
	/** Another part is saving. */
	busy: boolean;
	onStale: () => void;
};

/** No question before the change: the same button takes it back. */
export function CustomerStatus({ customer, busy, onStale }: Props) {
	const change = useChangeCustomerActive(customer.id);
	const Icon = change.isPending ? LoaderCircle : customer.active ? CircleMinus : CircleCheck;

	const save = async () => {
		try {
			await change.mutateAsync({ active: !customer.active, version: customer.version });
		} catch (error) {
			if (isStale(error)) {
				onStale();
			}
		}
	};

	return (
		<Section title="Status">
			{change.error != null && !isStale(change.error) && <ErrorAlert error={change.error} />}
			<div role="status">
				<ActiveMark active={customer.active} />
			</div>
			{/* One button for both, so it keeps the focus after the change. */}
			<Button
				variant="outline"
				className="justify-self-start"
				disabled={busy || change.isPending}
				aria-busy={change.isPending}
				focusableWhenDisabled
				onClick={save}
			>
				<Icon className={change.isPending ? "animate-spin" : undefined} aria-hidden />
				{customer.active ? "Deactivate customer" : "Activate customer"}
			</Button>
			<p className="text-muted-foreground">
				{customer.active
					? "An inactive customer cannot be chosen in a new order or invoice. The open ones go on."
					: "This customer cannot be chosen in a new order or invoice."}
			</p>
		</Section>
	);
}
