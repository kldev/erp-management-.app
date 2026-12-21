import type { AddressBody } from "#/api/generated/models";
import { COUNTRY_NAMES } from "#/texts/countries";

/** As on an envelope, in three lines. */
export function AddressText({ value }: { value: AddressBody }) {
	return (
		<address className="not-italic">
			{value.street}
			<br />
			{value.postalCode} {value.city}
			<br />
			{COUNTRY_NAMES[value.country]}
		</address>
	);
}
