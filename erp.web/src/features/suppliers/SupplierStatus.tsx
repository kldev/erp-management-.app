import { CircleCheck, CircleMinus, LoaderCircle } from "lucide-react";
import type { SupplierResponse } from "#/api/generated/models";
import { isStale } from "#/api/placeErrors";
import { ActiveMark } from "#/components/ActiveMark";
import { ErrorAlert } from "#/components/ErrorAlert";
import { Section } from "#/components/Section";
import { Button } from "#/components/ui/button";
import { useChangeSupplierActive } from "#/features/suppliers/supplierQueries";

type Props = {
	supplier: SupplierResponse;
	/** Another part is saving. */
	busy: boolean;
	onStale: () => void;
};

/** No question before the change: the same button takes it back. */
export function SupplierStatus({ supplier, busy, onStale }: Props) {
	const change = useChangeSupplierActive(supplier.id);
	const Icon = change.isPending ? LoaderCircle : supplier.active ? CircleMinus : CircleCheck;

	const save = async () => {
		try {
			await change.mutateAsync({ active: !supplier.active, version: supplier.version });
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
				<ActiveMark active={supplier.active} />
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
				{supplier.active ? "Deactivate supplier" : "Activate supplier"}
			</Button>
			<p className="text-muted-foreground">
				{supplier.active
					? "No draft with an inactive supplier can be saved or submitted. Submitted purchases go on."
					: "No draft with this supplier can be saved or submitted. Submitted purchases go on."}
			</p>
		</Section>
	);
}
