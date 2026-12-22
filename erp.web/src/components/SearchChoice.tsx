import { Combobox } from "@base-ui/react/combobox";
import { type QueryKey, useQuery } from "@tanstack/react-query";
import { ChevronDown, LoaderCircle, X } from "lucide-react";
import { type ReactNode, useRef, useState } from "react";
import { Field, type FieldTexts } from "#/components/Field";
import { usePaused } from "#/components/usePaused";
import { errorText } from "#/texts/refusals";

type Found<T> = { items: T[]; hasMore: boolean };

type Props<T extends { id: string }> = FieldTexts & {
	/** The name of the field in the request, by which a form finds it. */
	name: string;
	/** What a person may look for, e.g. "Name or tax number". */
	placeholder: string;
	/** Always null when each choice is only added somewhere, and then the field is empty again. */
	value: T | null;
	onChoose: (item: T | null) => void;
	/** Without a text it finds the first ones. */
	query: (text: string | undefined) => { queryKey: QueryKey; queryFn: () => Promise<Found<T>> };
	nameOf: (item: T) => string;
	/** One item on the list. */
	children: (item: T) => ReactNode;
	maxLength: number;
};

/**
 * A choice from more things than a select can hold. The server looks for them while the person types. The
 * chosen one is a badge next to the text, so another one can be looked for at once.
 */
export function SearchChoice<T extends { id: string }>({
	name,
	placeholder,
	value,
	onChoose,
	query,
	nameOf,
	children,
	maxLength,
	...texts
}: Props<T>) {
	const [open, setOpen] = useState(false);
	const [typed, setTyped] = useState("");
	const frame = useRef<HTMLDivElement>(null);
	const input = useRef<HTMLInputElement>(null);
	const wanted = typed.trim();
	const searched = usePaused(wanted);
	const found = useQuery({
		...query(searched || undefined),
		enabled: open,
		staleTime: 5_000,
	});
	// Earlier results are not shown in the meantime, because Enter would choose something not looked for.
	const current = searched === wanted && !found.isFetching ? found.data : undefined;
	const searching = !current && !found.error;

	const remove = () => {
		onChoose(null);
		// The pressed button is gone, and the next thing to do is to choose again.
		input.current?.focus();
	};

	return (
		<Combobox.Root
			items={current?.items ?? []}
			filter={null}
			autoHighlight
			value={value}
			// Clearing the text is not removing the choice, which has its own button.
			onValueChange={(item) => item && onChoose(item)}
			itemToStringLabel={nameOf}
			isItemEqualToValue={(item, chosen) => item.id === chosen.id}
			open={open}
			onOpenChange={(next) => {
				setOpen(next);
				if (!next) {
					setTyped("");
				}
			}}
			inputValue={typed}
			// After a choice the library would put its name here, but the badge shows it.
			onInputValueChange={(next, { reason }) => setTyped(reason === "input-change" ? next : "")}
		>
			<Field {...texts}>
				{(control) => (
					<div
						ref={frame}
						className="relative flex h-8 w-full min-w-0 items-center rounded-lg border border-input bg-card pr-9 transition-colors has-[input:focus-visible]:outline-2 has-[input:focus-visible]:outline-offset-2 has-[input:focus-visible]:outline-primary has-aria-invalid:border-destructive has-aria-invalid:inset-ring has-aria-invalid:inset-ring-destructive"
					>
						{value && (
							<span className="ml-1 flex h-6 min-w-0 items-center rounded-md bg-accent pl-2 text-sm font-medium text-accent-foreground">
								<span id={`${control.id}-chosen`} className="truncate" title={nameOf(value)}>
									{nameOf(value)}
								</span>
								<button
									type="button"
									aria-label={`Remove ${nameOf(value)}`}
									className="grid size-6 shrink-0 place-items-center rounded-md hover:text-destructive"
									onClick={remove}
								>
									<X className="size-3.5" aria-hidden />
								</button>
							</span>
						)}
						<Combobox.Input
							{...control}
							ref={input}
							aria-describedby={
								[value && `${control.id}-chosen`, control["aria-describedby"]]
									.filter(Boolean)
									.join(" ") || undefined
							}
							name={name}
							placeholder={value ? undefined : placeholder}
							onKeyDown={(event) => {
								// Pressed before there is anything to choose, it would drop the text or send the form.
								if (event.key === "Enter" && open && !current?.items.length) {
									event.preventDefault();
									event.preventBaseUIHandler();
								}
								// Held down to delete the text, it must not go on to the choice.
								if (event.key === "Backspace" && value && !typed && !event.repeat) {
									remove();
								}
							}}
							maxLength={maxLength}
							className="h-full min-w-12 flex-1 rounded-lg bg-transparent px-2.5 text-base outline-none! placeholder:text-muted-foreground md:text-sm"
						/>
						<Combobox.Trigger
							aria-label={`Show choices: ${texts.label}`}
							className="absolute inset-y-0 right-0 grid w-9 place-items-center text-muted-foreground"
						>
							<ChevronDown className="size-4" aria-hidden />
						</Combobox.Trigger>
					</div>
				)}
			</Field>
			<Combobox.Portal>
				<Combobox.Positioner anchor={frame} sideOffset={4} className="z-10">
					<Combobox.Popup
						// The field has the focus all the time. After a choice the page may move it on.
						finalFocus={false}
						aria-busy={searching}
						className="max-h-[min(var(--available-height),22rem)] w-(--anchor-width) overflow-y-auto overscroll-contain rounded-lg border bg-card py-1 shadow-dialog outline-none"
					>
						{/* Always there, so a screen reader hears each change. */}
						<Combobox.Status className="text-muted-foreground *:px-2.5 *:py-1.5">
							{searching ? (
								<p className="flex items-center gap-2">
									<LoaderCircle className="size-4 animate-spin" aria-hidden />
									Searching…
								</p>
							) : (
								statusOf(found.error, current)
							)}
						</Combobox.Status>
						<Combobox.List>
							{(item: T) => (
								<Combobox.Item
									key={item.id}
									value={item}
									className="cursor-default px-2.5 py-1.5 outline-none select-none data-highlighted:bg-accent"
								>
									{children(item)}
								</Combobox.Item>
							)}
						</Combobox.List>
					</Combobox.Popup>
				</Combobox.Positioner>
			</Combobox.Portal>
		</Combobox.Root>
	);
}

function statusOf(error: unknown, found: Found<unknown> | undefined) {
	if (error) {
		return <p className="text-destructive">{errorText(error)}</p>;
	}
	if (found?.items.length === 0) {
		return <p>Nothing found.</p>;
	}
	return found?.hasMore && <p>These are the first ones. Type more to find others.</p>;
}
