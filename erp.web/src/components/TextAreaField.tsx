import { cn } from "cn";
import type { ComponentProps } from "react";
import { Field, type FieldTexts } from "#/components/Field";
import { CONTROL } from "#/components/ui/control";

type Props = Omit<ComponentProps<"textarea">, "id"> & FieldTexts;

export function TextAreaField({ label, hint, error, ...textarea }: Props) {
	return (
		<Field label={label} hint={hint} error={error}>
			{(control) => (
				<textarea {...textarea} {...control} className={cn(CONTROL, "min-h-20 py-1.5")} />
			)}
		</Field>
	);
}
