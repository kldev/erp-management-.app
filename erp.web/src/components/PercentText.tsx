/** A percent as people read it, e.g. 12.5% and not 12.50. Nothing to show is a dash. */
export function PercentText({ value }: { value: string }) {
	const percent = value.replace(/\.?0+$/, "");
	return <span>{percent === "" || percent === "0" ? "–" : `${percent}%`}</span>;
}
