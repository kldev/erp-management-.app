import type { TaxBasis } from "#/api/generated/models";
import { TAX_BASIS_NAMES } from "#/texts/invoices";

/** A rate as people read it, e.g. 23%. Unlike a discount, 0% is a rate too. An unusual one says why. */
export function VatRateText({ value, basis = "domestic" }: { value: string; basis?: TaxBasis }) {
	const reason = TAX_BASIS_NAMES[basis];
	return (
		<>
			<span className="whitespace-nowrap">{`${Number(value)}%`}</span>
			{reason && `, ${reason}`}
		</>
	);
}
