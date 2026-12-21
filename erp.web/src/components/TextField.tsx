import { type ComponentProps, type ReactNode, useId } from "react";
import { Input } from "#/components/ui/input";
import { Label } from "#/components/ui/label";

type Props = Omit<ComponentProps<"input">, "id"> & {
	label: string;
	hint?: ReactNode;
	error?: string;
};

/** A labelled input. A screen reader hears the hint and the error together with the field. */
export function TextField({ label, hint, error, ...input }: Props) {
	const id = useId();
	const described = [hint && `${id}-hint`, error && `${id}-error`].filter(Boolean).join(" ");
	return (
		<div className="grid gap-1.5">
			<Label htmlFor={id}>{label}</Label>
			<Input
				{...input}
				id={id}
				aria-invalid={error ? true : undefined}
				aria-describedby={described || undefined}
				className="h-10 bg-card"
			/>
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
	);
}
