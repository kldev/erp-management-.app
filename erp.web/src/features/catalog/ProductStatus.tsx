import { CircleCheck, CircleMinus, LoaderCircle } from "lucide-react";
import { isStale } from "#/api/placeErrors";
import { ActiveMark } from "#/components/ActiveMark";
import { ErrorAlert } from "#/components/ErrorAlert";
import { Section } from "#/components/Section";
import { Button } from "#/components/ui/button";
import { useChangeProductActive } from "#/features/catalog/catalogQueries";
import type { ProductPartProps } from "#/features/catalog/ProductPage";

/** No question before the change: the same button takes it back. */
export function ProductStatus({ product, busy, onSaved, onStale }: ProductPartProps) {
	const change = useChangeProductActive(product.id);
	const Icon = change.isPending ? LoaderCircle : product.active ? CircleMinus : CircleCheck;

	const save = async () => {
		const active = !product.active;
		try {
			const { version } = await change.mutateAsync({ active, version: product.version });
			onSaved({ active }, version);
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
				<ActiveMark active={product.active} />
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
				{product.active ? "Deactivate product" : "Activate product"}
			</Button>
			<p className="text-muted-foreground">
				{product.active
					? "An inactive product cannot be added to new documents. The existing ones do not change."
					: "This product cannot be added to new documents."}
			</p>
		</Section>
	);
}
