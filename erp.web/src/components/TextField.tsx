import { type ComponentProps, type ReactNode, useId } from "react";
import { Input } from "#/components/ui/input";
import { Label } from "#/components/ui/label";

type Props = Omit<ComponentProps<"input">, "id"> & {
	label: string;
	hint?: ReactNode;
	error?: string;
	/** A button at the end of the input. */
	button?: ReactNode;
};

/** A labelled input. The label is at the side when the form has room for it. A screen reader hears the hint and the error together with the field. */
export function TextField({ label, hint, error, button, ...input }: Props) {
	const id = useId();
	const described = [hint && `${id}-hint`, error && `${id}-error`].filter(Boolean).join(" ");
	return (
		<div className="@container">
			<div className="grid gap-x-2 gap-y-1.5 @md:grid-cols-[9rem_1fr] @md:*:not-first:col-start-2">
				<Label htmlFor={id}>{label}</Label>
				<div className="flex gap-2">
					<Input
						{...input}
						id={id}
						aria-invalid={error ? true : undefined}
						aria-describedby={described || undefined}
					/>
					{button}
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
