import { Combobox } from "@base-ui/react/combobox";
import { type QueryKey, useQuery } from "@tanstack/react-query";
import { ChevronDown, LoaderCircle } from "lucide-react";
import { type ReactNode, useEffect, useState } from "react";
import { Field, type FieldTexts } from "#/components/Field";
import { CONTROL } from "#/components/ui/control";
import { errorText } from "#/texts/refusals";

type Found<T> = { items: T[]; hasMore: boolean };

type Props<T extends { id: string }> = FieldTexts & {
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

/** A choice from more things than a select can hold. The server looks for them while the person types. */
export function SearchChoice<T extends { id: string }>({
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
	const [text, setText] = useState(value ? nameOf(value) : "");
	/** Only what was typed. The name of the chosen item is not something to look for. */
	const [typed, setTyped] = useState("");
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

	return (
		<Combobox.Root
			items={current?.items ?? []}
			filter={null}
			autoHighlight
			value={value}
			onValueChange={onChoose}
			itemToStringLabel={nameOf}
			isItemEqualToValue={(item, chosen) => item.id === chosen.id}
			open={open}
			onOpenChange={(next) => {
				setOpen(next);
				if (!next) {
					setTyped("");
				}
			}}
			inputValue={text}
			onInputValueChange={(next, { reason }) => {
				if (reason === "input-change") {
					setTyped(next);
				}
				setText(next);
			}}
		>
			<Field {...texts}>
				{(control) => (
					<div className="relative w-full">
						<Combobox.Input
							{...control}
							placeholder={placeholder}
							onKeyDown={(event) => {
								// Pressed before there is anything to choose, it would drop the text or send the form.
								if (event.key === "Enter" && open && !current?.items.length) {
									event.preventDefault();
									event.preventBaseUIHandler();
								}
							}}
							maxLength={maxLength}
							className={`${CONTROL} h-8 pr-9 placeholder:text-muted-foreground`}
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
				<Combobox.Positioner sideOffset={4} className="z-10">
					<Combobox.Popup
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

/** The text after a short pause in typing. */
function usePaused(text: string) {
	const [paused, setPaused] = useState(text);
	useEffect(() => {
		const pause = setTimeout(() => setPaused(text), 250);
		return () => clearTimeout(pause);
	}, [text]);
	return paused;
}
