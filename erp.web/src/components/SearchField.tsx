import { Search } from "lucide-react";
import { useCallback, useEffect, useRef } from "react";
import { Input } from "#/components/ui/input";

type Props = {
	label: string;
	value: string | undefined;
	maxLength: number;
	onSearch: (text: string | undefined) => void;
};

/** Searches while the person types, after a short pause. */
export function SearchField({ label, value = "", maxLength, onSearch }: Props) {
	const input = useRef<HTMLInputElement>(null);
	const pause = useRef<ReturnType<typeof setTimeout>>(undefined);
	const sent = useRef(value);
	const search = useRef(onSearch);
	useEffect(() => {
		search.current = onSearch;
	});

	const searchSoon = useCallback(() => {
		clearTimeout(pause.current);
		pause.current = setTimeout(() => {
			const text = input.current?.value.trim() ?? "";
			if (text !== sent.current) {
				sent.current = text;
				search.current(text || undefined);
			}
		}, 300);
	}, []);

	// Letters typed before this script was loaded also count.
	useEffect(() => {
		searchSoon();
		return () => clearTimeout(pause.current);
	}, [searchSoon]);

	// The address was changed by something else, e.g. the Back button. What is being typed is left alone.
	useEffect(() => {
		if (value !== sent.current && input.current) {
			clearTimeout(pause.current);
			sent.current = value;
			input.current.value = value;
		}
	}, [value]);

	return (
		<div className="relative w-full sm:w-80">
			<Search
				className="pointer-events-none absolute top-2 left-2.5 size-4 text-muted-foreground"
				aria-hidden
			/>
			<Input
				ref={input}
				type="search"
				aria-label={`Search: ${label}`}
				placeholder={label}
				defaultValue={value}
				maxLength={maxLength}
				onChange={searchSoon}
				className="pl-8"
			/>
		</div>
	);
}
