import { cn } from "cn";
import type { ComponentProps } from "react";
import { Field, type FieldTexts } from "#/components/Field";
import { CONTROL } from "#/components/ui/control";

type Option = { value: string; name: string };

type Props = Omit<ComponentProps<"select">, "id" | "children"> &
	FieldTexts & {
		/** Either options, or groups of them with a name. */
		options: (Option | { group: string; options: Option[] })[];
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
					{options.map((option) =>
						"group" in option ? (
							<optgroup key={option.group} label={option.group}>
								{option.options.map(toOption)}
							</optgroup>
						) : (
							toOption(option)
						),
					)}
				</select>
			)}
		</Field>
	);
}

const toOption = ({ value, name }: Option) => (
	<option key={value} value={value}>
		{name}
	</option>
);
