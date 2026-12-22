import { Link } from "@tanstack/react-router";
import { cn } from "cn";
import { useRef, useState } from "react";
import { DateField } from "#/components/DateField";
import { daySchema } from "#/components/daySchema";
import { dayText } from "#/components/days";
import { Button } from "#/components/ui/button";
import { commonPeriods, type Period } from "#/features/reports/period";

type Texts = Partial<Record<keyof Period, string>>;

type Props = {
	period: Period;
	/** Why the server refused this period. */
	refused: Texts;
	onChoose: (period: Period) => void;
};

const FIELDS = [
	{ name: "from", label: "From" },
	{ name: "to", label: "To" },
] as const;

const typedOf = ({ from, to }: Period) => ({ from: dayText(from), to: dayText(to) });

/** Two dates to type, and the most common periods as links. */
export function PeriodForm({ period, refused, onChoose }: Props) {
	const element = useRef<HTMLFormElement>(null);
	const [shown, setShown] = useState(period);
	const [typed, setTyped] = useState(() => typedOf(period));
	const [errors, setErrors] = useState<Texts>({});
	// Also after a link or the Back button. The form stays the same one, so it keeps the focus.
	if (shown.from !== period.from || shown.to !== period.to) {
		setShown(period);
		setTyped(typedOf(period));
		setErrors({});
	}

	const submit = () => {
		const from = daySchema.safeParse(typed.from);
		const to = daySchema.safeParse(typed.to);
		if (from.success && to.success) {
			setErrors({});
			onChoose({ from: from.data, to: to.data });
			return;
		}
		setErrors({ from: from.error?.issues[0]?.message, to: to.error?.issues[0]?.message });
		const first = from.success ? "to" : "from";
		element.current?.querySelector<HTMLInputElement>(`[name="${first}"]`)?.focus();
	};

	return (
		<div className="grid gap-3">
			<form
				ref={element}
				noValidate
				aria-label="Period"
				className="flex flex-wrap items-start gap-x-4 gap-y-3"
				onSubmit={(event) => {
					event.preventDefault();
					submit();
				}}
			>
				{FIELDS.map(({ name, label }) => (
					<div key={name} className="w-52 max-sm:w-full">
						<DateField
							name={name}
							label={label}
							value={typed[name]}
							onChange={(text) => setTyped((before) => ({ ...before, [name]: text }))}
							error={errors[name] ?? refused[name]}
						/>
					</div>
				))}
				<Button type="submit" variant="outline" className="sm:mt-5.25">
					Show
				</Button>
			</form>
			<nav aria-label="Common periods" className="flex flex-wrap gap-x-4 gap-y-1">
				{commonPeriods().map(({ name, period: { from, to } }) => {
					const current = from === period.from && to === period.to;
					return (
						<Link
							key={name}
							to="/reports/sales"
							search={{ from, to }}
							aria-current={current ? "true" : undefined}
							className={cn(
								"py-1 font-medium text-primary hover:underline",
								current && "underline",
							)}
						>
							{name}
						</Link>
					);
				})}
			</nav>
		</div>
	);
}
