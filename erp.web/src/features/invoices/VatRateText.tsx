/** A rate as people read it, e.g. 23%. Unlike a discount, 0% is a rate too. */
export function VatRateText({ value }: { value: string }) {
	return <span className="whitespace-nowrap">{`${Number(value)}%`}</span>;
}
