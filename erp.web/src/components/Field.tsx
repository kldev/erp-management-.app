import { type ReactNode, useId } from "react";
import { Label } from "#/components/ui/label";

export type FieldTexts = {
	label: string;
	hint?: ReactNode;
	error?: string;
};

type Props = FieldTexts & {
	/** Something at the end of the control, e.g. a button. */
	end?: ReactNode;
	/** The control. It must take these attributes, which connect it with the texts. */
	children: (control: {
		id: string;
		"aria-invalid": true | undefined;
		"aria-describedby": string | undefined;
	}) => ReactNode;
};

/** The label is at the side when the form has room for it. A screen reader hears the hint and the error together with the control. */
export function Field({ label, hint, error, end, children }: Props) {
	const id = useId();
	const described = [hint && `${id}-hint`, error && `${id}-error`].filter(Boolean).join(" ");
	return (
		<div className="@container">
			<div className="grid gap-x-2 gap-y-1.5 @md:grid-cols-[9rem_1fr] @md:*:not-first:col-start-2">
				<Label htmlFor={id}>{label}</Label>
				<div className="flex min-w-0 items-center gap-2">
					{children({
						id,
						"aria-invalid": error ? true : undefined,
						"aria-describedby": described || undefined,
					})}
					{end}
				</div>
				{hint && (
					<p id={`${id}-hint`} className="text-sm text-muted-foreground">
						{hint}
					</p>
				)}
				{error && (
					<p id={`${id}-error`} className="text-sm font-medium text-destructive">
						{error}
					</p>
				)}
			</div>
		</div>
	);
}
