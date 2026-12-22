import { renderToStaticMarkup as render } from "react-dom/server";
import { expect, test } from "vitest";
import { CountryField } from "#/components/CountryField";
import { COUNTRY_NAMES, EU_COUNTRIES } from "#/texts/countries";

test("the favorite countries come first and no country is there twice", () => {
	const html = render(<CountryField label="Country" value="DE" onChange={() => {}} />);
	const codes = [...html.matchAll(/<option value="([A-Z]{2})"/g)].map(([, code]) => code);

	expect(codes.slice(0, 6)).toEqual(["PL", "BE", "DE", "IT", "FR", "AF"]);
	expect(codes.toSorted()).toEqual(Object.keys(COUNTRY_NAMES).toSorted());
	expect(html).toContain('<option value="DE" selected="">Germany');
});

test("a shorter list has only its countries, in the same order", () => {
	const html = render(
		<CountryField label="Country" value="PL" among={EU_COUNTRIES} onChange={() => {}} />,
	);
	const codes = [...html.matchAll(/<option value="([A-Z]{2})"/g)].map(([, code]) => code);

	expect(codes).toHaveLength(27);
	expect(codes.slice(0, 6)).toEqual(["PL", "BE", "DE", "IT", "FR", "AT"]);
	expect(codes.toSorted()).toEqual(EU_COUNTRIES.toSorted());
});
