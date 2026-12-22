import type { ExchangeRateBody } from "#/api/generated/models";
import { DateText } from "#/components/DateText";

/** Where the rate comes from is a part of it: anybody can check it in the table of the bank. */
export function ExchangeRateText({ value: { rate, table, date } }: { value: ExchangeRateBody }) {
	return (
		<>
			<span className="whitespace-nowrap">1 EUR = {rate} PLN</span>, NBP table{" "}
			<span className="whitespace-nowrap">{table}</span> of <DateText value={date} />
		</>
	);
}
