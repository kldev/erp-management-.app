import { LoaderCircle } from "lucide-react";
import type { ComponentProps } from "react";
import { Button } from "#/components/ui/button";

/** While it is saving, another click sends nothing. It stays focusable, so the keyboard keeps its place. */
export function SubmitButton({
	saving,
	disabled,
	children,
	...button
}: ComponentProps<typeof Button> & { saving: boolean }) {
	return (
		<Button
			{...button}
			type="submit"
			disabled={saving || disabled}
			focusableWhenDisabled
			aria-busy={saving}
		>
			{saving && <LoaderCircle className="animate-spin" aria-hidden />}
			{children}
		</Button>
	);
}
