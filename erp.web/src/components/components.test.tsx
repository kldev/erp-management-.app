import { renderToStaticMarkup as render } from "react-dom/server";
import { expect, test } from "vitest";
import { ApiError } from "#/api/ApiError";
import { DataState } from "#/components/DataState";
import { SubmitButton } from "#/components/SubmitButton";
import { TextField } from "#/components/TextField";

test("a field is connected with its label, hint and error", () => {
	const html = render(<TextField label="E-mail" hint="Used to sign in" error="Required" />);

	const id = /<input[^>]* id="([^"]+)"/.exec(html)?.[1];
	expect(html).toContain(`for="${id}"`);
	expect(html).toContain(`aria-describedby="${id}-hint ${id}-error"`);
	expect(html).toContain('aria-invalid="true"');
});

test("a field without an error is not marked as wrong", () => {
	const html = render(<TextField label="E-mail" />);

	expect(html).not.toContain('aria-invalid="true"');
	expect(html).not.toContain("aria-describedby");
});

test("a saving button cannot be pressed again", () => {
	expect(render(<SubmitButton saving>Save</SubmitButton>)).toContain('aria-disabled="true"');
	expect(render(<SubmitButton saving={false}>Save</SubmitButton>)).not.toContain(
		'aria-disabled="true"',
	);
});

const show = (data: string[] | undefined, error: unknown = null) =>
	render(
		<DataState
			query={{ data, error, refetch: () => {} }}
			isEmpty={(rows) => rows.length === 0}
			empty="No accounts"
		>
			{(rows) => rows.join()}
		</DataState>,
	);

test("shows which of the four states it is", () => {
	expect(show(undefined)).toContain("Loading");
	expect(show([])).toContain("No accounts");
	expect(show(["Ewa"])).toBe("Ewa");

	const failed = show(undefined, new ApiError(503, null));
	expect(failed).toContain("Try again");
	expect(failed).toContain('role="alert"');
	expect(failed).not.toContain("No accounts");
});
