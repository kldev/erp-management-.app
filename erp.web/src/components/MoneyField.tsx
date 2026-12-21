import type { ComponentProps } from "react";
import type { Currency } from "#/api/generated/models";
import { TextField } from "#/components/TextField";

type Props = Omit<ComponentProps<typeof TextField>, "type" | "inputMode" | "end"> & {
	currency: Currency;
};

/** The amount stays a text all the way to the API, so no digit changes. */
export function MoneyField({ currency, ...field }: Props) {
	return (
		<TextField
			{...field}
			inputMode="decimal"
			autoComplete="off"
			className="text-right"
			end={<span className="text-muted-foreground">{currency}</span>}
		/>
	);
}

/** People in Poland type a comma, and the API takes only a dot. */
export function toAmount(typed: string) {
	return typed.trim().replace(",", ".");
}
