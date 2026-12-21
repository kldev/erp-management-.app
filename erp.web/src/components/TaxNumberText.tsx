import type { TaxNumberBody } from "#/api/generated/models";

/** With the prefix used in the EU. Greece is GR, but its prefix is EL. */
export function TaxNumberText({ value }: { value: TaxNumberBody | null }) {
	if (!value) {
		return <span className="text-muted-foreground">–</span>;
	}
	const prefix = value.country === "GR" ? "EL" : value.country;
	return (
		<span className="whitespace-nowrap">
			{prefix} {value.number}
		</span>
	);
}
