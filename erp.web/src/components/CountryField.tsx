import type { ComponentProps } from "react";
import type { CountryCode } from "#/api/generated/models";
import { SelectField } from "#/components/SelectField";
import { COUNTRY_NAMES, FAVORITE_COUNTRIES } from "#/texts/countries";

type Props = Omit<ComponentProps<typeof SelectField>, "options" | "onChange" | "value"> & {
	value: CountryCode;
	onChange: (country: CountryCode) => void;
};

const toOption = (country: CountryCode) => ({ value: country, name: COUNTRY_NAMES[country] });

/** Each country is there once, so typing its first letters finds it at once. */
const OPTIONS = [
	{ group: "Favorites", options: FAVORITE_COUNTRIES.map(toOption) },
	{
		group: "Other countries",
		options: (Object.keys(COUNTRY_NAMES) as CountryCode[])
			.filter((country) => !FAVORITE_COUNTRIES.includes(country))
			.map(toOption),
	},
];

export function CountryField({ onChange, ...field }: Props) {
	return (
		<SelectField
			{...field}
			options={OPTIONS}
			onChange={(event) => onChange(event.target.value as CountryCode)}
		/>
	);
}
