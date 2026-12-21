import type { MoneyBody } from "#/api/generated/models";

/** An amount as people read it, e.g. 13,840.70 PLN. */
export function MoneyText({ value: { amount, currency } }: { value: MoneyBody }) {
	return (
		<span className="whitespace-nowrap">
			{groupThousands(amount)} <span className="text-muted-foreground">{currency}</span>
		</span>
	);
}

/** Works on the text, because a number could change the last digits. */
export function groupThousands(amount: string) {
	const [whole = "", ...decimals] = amount.split(".");
	return [whole.replace(/\B(?=(\d{3})+$)/g, ","), ...decimals].join(".");
}
