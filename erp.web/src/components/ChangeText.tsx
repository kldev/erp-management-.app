import { groupThousands } from "#/components/MoneyText";

/** A difference always has a sign, e.g. +100 or −30. */
export function ChangeText({ change }: { change: number }) {
	return (
		<span className="whitespace-nowrap">
			{change < 0 ? "−" : "+"}
			{groupThousands(String(Math.abs(change)))}
		</span>
	);
}
