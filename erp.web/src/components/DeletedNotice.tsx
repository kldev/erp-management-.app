import { useQueryClient } from "@tanstack/react-query";
import { type ReactNode, useEffect, useRef, useState } from "react";
import { SuccessAlert } from "#/components/SuccessAlert";

type Props = {
	/** Where the name of what was deleted is kept in memory. Must not change. */
	nameKey: string[];
	children: (name: string) => ReactNode;
};

/** Shown once, to the person who has just deleted a draft. Its page is gone, so this takes the focus. */
export function DeletedNotice({ nameKey, children }: Props) {
	const queryClient = useQueryClient();
	const [name] = useState(() => queryClient.getQueryData<string>(nameKey));
	const notice = useRef<HTMLDivElement>(null);
	useEffect(() => {
		notice.current?.focus();
		queryClient.removeQueries({ queryKey: nameKey });
	}, [queryClient, nameKey]);
	return (
		name !== undefined && (
			<div ref={notice} tabIndex={-1} className="wrap-anywhere">
				<SuccessAlert>{children(name)}</SuccessAlert>
			</div>
		)
	);
}
