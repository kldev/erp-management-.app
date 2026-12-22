import { cn } from "cn";
import { ChevronLeft, ChevronRight } from "lucide-react";
import { type KeyboardEvent, useEffect, useRef } from "react";
import {
	addDays,
	addMonths,
	dayInPoland,
	MONTH_NAMES,
	partsOf,
	weekStart,
	weeksOfMonth,
} from "#/components/days";
import { Button } from "#/components/ui/button";

const WEEKDAYS = "Monday Tuesday Wednesday Thursday Friday Saturday Sunday".split(" ");

const FIRST = "2000-01-01";
const LAST = "2099-12-31";

/** No document of the company is outside of these years. */
export const withinYears = (day: string) => (day < FIRST ? FIRST : day > LAST ? LAST : day);

/** Where a key moves from a day. */
function move({ key, shiftKey }: KeyboardEvent, day: string) {
	switch (key) {
		case "ArrowLeft":
			return addDays(day, -1);
		case "ArrowRight":
			return addDays(day, 1);
		case "ArrowUp":
			return addDays(day, -7);
		case "ArrowDown":
			return addDays(day, 7);
		case "Home":
			return weekStart(day);
		case "End":
			return addDays(weekStart(day), 6);
		case "PageUp":
			return addMonths(day, shiftKey ? -12 : -1);
		case "PageDown":
			return addMonths(day, shiftKey ? 12 : 1);
	}
}

type Props = {
	/** The day that the keyboard is on. Its month is shown. */
	active: string;
	onActive: (day: string) => void;
	selected: string | undefined;
	onPick: (day: string) => void;
};

/** One month. Only one day is in the order of Tab, and the arrows go to the others. */
export function Calendar({ active, onActive, selected, onPick }: Props) {
	const grid = useRef<HTMLTableElement>(null);
	const moved = useRef(false);
	// The day may be in a month that was not on the screen when the key was pressed.
	useEffect(() => {
		if (moved.current && active) {
			moved.current = false;
			grid.current?.querySelector<HTMLElement>('[tabindex="0"]')?.focus();
		}
	}, [active]);

	const { year, month } = partsOf(active);
	const title = `${MONTH_NAMES[month - 1]} ${year}`;
	const turn = (months: number) => onActive(withinYears(addMonths(active, months)));

	return (
		<div className="grid gap-1.5">
			<div className="flex items-center justify-between">
				<Button variant="ghost" size="icon" aria-label="Previous month" onClick={() => turn(-1)}>
					<ChevronLeft aria-hidden />
				</Button>
				<p aria-live="polite" className="font-semibold">
					{title}
				</p>
				<Button variant="ghost" size="icon" aria-label="Next month" onClick={() => turn(1)}>
					<ChevronRight aria-hidden />
				</Button>
			</div>
			<table
				ref={grid}
				// biome-ignore lint/a11y/noNoninteractiveElementToInteractiveRole: with this role a screen reader leaves the arrows to us.
				role="grid"
				aria-label={title}
				onKeyDown={(event) => {
					const next = move(event, active);
					if (next) {
						event.preventDefault();
						moved.current = withinYears(next) !== active;
						onActive(withinYears(next));
					}
				}}
			>
				<thead>
					<tr>
						{WEEKDAYS.map((name) => (
							<th
								key={name}
								scope="col"
								abbr={name}
								className="h-8 text-center text-xs font-medium text-muted-foreground"
							>
								{name.slice(0, 2)}
							</th>
						))}
					</tr>
				</thead>
				<tbody>
					{weeksOfMonth(active).map((days) => (
						<tr key={days[0]}>
							{days.map((day) => (
								<td key={day} className="p-0">
									<Day
										day={day}
										active={day === active}
										selected={day === selected}
										outside={partsOf(day).month !== month}
										onPick={onPick}
									/>
								</td>
							))}
						</tr>
					))}
				</tbody>
			</table>
		</div>
	);
}

type DayProps = {
	day: string;
	active: boolean;
	selected: boolean;
	/** Of the month before or after. */
	outside: boolean;
	onPick: (day: string) => void;
};

function Day({ day, active, selected, outside, onPick }: DayProps) {
	const { year, month, date } = partsOf(day);
	const today = day === dayInPoland();
	return (
		<button
			type="button"
			tabIndex={active ? 0 : -1}
			aria-label={`${date} ${MONTH_NAMES[month - 1]} ${year}`}
			aria-pressed={selected}
			aria-current={today ? "date" : undefined}
			onClick={() => onPick(day)}
			className={cn(
				"grid size-9 place-items-center rounded-lg tabular-nums transition-colors hover:bg-accent",
				outside && "text-muted-foreground",
				today && "font-semibold inset-ring inset-ring-primary",
				selected && "bg-primary font-semibold text-primary-foreground hover:bg-primary/90",
			)}
		>
			{date}
		</button>
	);
}
