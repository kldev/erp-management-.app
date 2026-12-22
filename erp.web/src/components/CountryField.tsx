import type { ComponentProps } from "react";
import type { CountryCode } from "#/api/generated/models";
import { SelectField } from "#/components/SelectField";
import { COUNTRY_NAMES, FAVORITE_COUNTRIES } from "#/texts/countries";

type Props = Omit<ComponentProps<typeof SelectField>, "options" | "onChange" | "value"> & {
	value: CountryCode;
	onChange: (country: CountryCode) => void;
	/** Without it all countries of the world. */
	among?: readonly CountryCode[];
};

const ALL = Object.keys(COUNTRY_NAMES) as CountryCode[];

const toOption = (country: CountryCode) => ({ value: country, name: COUNTRY_NAMES[country] });

/** Each country is there once, so typing its first letters finds it at once. */
const optionsOf = (among: readonly CountryCode[]) => [
	{
		group: "Favorites",
		options: FAVORITE_COUNTRIES.filter((country) => among.includes(country)).map(toOption),
	},
	{
		group: "Other countries",
		options: ALL.filter(
			(country) => among.includes(country) && !FAVORITE_COUNTRIES.includes(country),
		).map(toOption),
	},
];

export function CountryField({ onChange, among = ALL, ...field }: Props) {
	return (
		<SelectField
			{...field}
			options={optionsOf(among)}
			onChange={(event) => onChange(event.target.value as CountryCode)}
		/>
	);
}
