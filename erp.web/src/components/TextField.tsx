import type { ComponentProps, ReactNode } from "react";
import { Field, type FieldTexts } from "#/components/Field";
import { Input } from "#/components/ui/input";

type Props = Omit<ComponentProps<"input">, "id"> & FieldTexts & { end?: ReactNode };

export function TextField({ label, hint, error, end, ...input }: Props) {
	return (
		<Field label={label} hint={hint} error={error} end={end}>
			{(control) => <Input {...input} {...control} />}
		</Field>
	);
}
