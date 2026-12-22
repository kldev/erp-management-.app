import { Popover } from "@base-ui/react/popover";
import { CalendarDays } from "lucide-react";
import { useRef, useState } from "react";
import { Calendar, withinYears } from "#/components/Calendar";
import { dayInPoland, dayText, readDay } from "#/components/days";
import { Field, type FieldTexts } from "#/components/Field";
import { useMarkTyped } from "#/components/FormDialog";
import { Button } from "#/components/ui/button";
import { Input } from "#/components/ui/input";

type Props = FieldTexts & {
	/** The name of the field in the request, by which a form finds it. */
	name: string;
	/** What is typed, so a wrong date is not lost. The schema of the form reads it with daySchema. */
	value: string;
	onChange: (typed: string) => void;
};

/** A date to type, or to choose from a calendar. */
export function DateField({ name, value, onChange, ...texts }: Props) {
	const [open, setOpen] = useState(false);
	const [active, setActive] = useState("");
	const markTyped = useMarkTyped();
	const frame = useRef<HTMLDivElement>(null);
	const popup = useRef<HTMLDivElement>(null);
	const day = readDay(value);

	const change = (next: boolean) => {
		if (next) {
			setActive(withinYears(day ?? dayInPoland()));
		}
		setOpen(next);
	};
	const pick = (picked: string) => {
		onChange(dayText(picked));
		markTyped();
		setOpen(false);
	};

	return (
		<Popover.Root open={open} onOpenChange={change}>
			<Field {...texts}>
				{(control) => (
					<div ref={frame} className="relative w-full">
						<Input
							{...control}
							name={name}
							autoComplete="off"
							placeholder="23 Oct 2026"
							className="pr-9"
							value={value}
							onChange={(event) => onChange(event.target.value)}
							// Shows how a date typed in another way was understood.
							onBlur={() => day && onChange(dayText(day))}
							onKeyDown={(event) => {
								if (event.key === "ArrowDown") {
									event.preventDefault();
									change(true);
								}
							}}
						/>
						<Popover.Trigger
							aria-label={`Open calendar: ${texts.label}`}
							className="absolute inset-y-0 right-0 grid w-9 place-items-center rounded-r-lg text-muted-foreground hover:text-foreground"
						>
							<CalendarDays className="size-4" aria-hidden />
						</Popover.Trigger>
					</div>
				)}
			</Field>
			<Popover.Portal>
				<Popover.Positioner anchor={frame} align="end" sideOffset={4} className="z-10">
					<Popover.Popup
						ref={popup}
						aria-label="Calendar"
						initialFocus={() => popup.current?.querySelector<HTMLElement>('td [tabindex="0"]')}
						className="grid gap-2 rounded-lg border bg-card p-3 shadow-dialog outline-none"
					>
						<Calendar active={active} onActive={setActive} selected={day} onPick={pick} />
						<Button
							variant="outline"
							size="sm"
							className="justify-self-end"
							onClick={() => pick(dayInPoland())}
						>
							Today
						</Button>
					</Popover.Popup>
				</Popover.Positioner>
			</Popover.Portal>
		</Popover.Root>
	);
}
