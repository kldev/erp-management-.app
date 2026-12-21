import { cn } from "cn";
import type { ComponentProps } from "react";
import { Field, type FieldTexts } from "#/components/Field";
import { CONTROL } from "#/components/ui/control";

type Props = Omit<ComponentProps<"select">, "id" | "children"> &
	FieldTexts & {
		options: { value: string; name: string }[];
		/** Shown until something is chosen. Without it the first option is chosen from the start. */
		placeholder?: string;
	};

/** The select of the browser, which also works well on a phone. */
export function SelectField({ label, hint, error, options, placeholder, ...select }: Props) {
	return (
		<Field label={label} hint={hint} error={error}>
			{(control) => (
				<select {...select} {...control} className={cn(CONTROL, "h-8 px-2")}>
					{placeholder && (
						<option value="" disabled>
							{placeholder}
						</option>
					)}
					{options.map(({ value, name }) => (
						<option key={value} value={value}>
							{name}
						</option>
					))}
				</select>
			)}
		</Field>
	);
}
