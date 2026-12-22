import type { ComponentProps } from "react";
import { Currency } from "#/api/generated/models";
import { SelectField } from "#/components/SelectField";

type Props = Omit<
	ComponentProps<typeof SelectField>,
	"label" | "options" | "onChange" | "value"
> & {
	value: Currency;
	onChange: (currency: Currency) => void;
};

const OPTIONS = Object.values(Currency).map((currency) => ({ value: currency, name: currency }));

/** One for the whole document. */
export function CurrencyField({ onChange, ...field }: Props) {
	return (
		<SelectField
			name="currency"
			{...field}
			label="Currency"
			options={OPTIONS}
			onChange={(event) => onChange(event.target.value as Currency)}
		/>
	);
}
