import { X } from "lucide-react";
import { useId } from "react";
import type { Currency, PreviewInvoiceLineResponse, VatCategory } from "#/api/generated/models";
import { MoneyText } from "#/components/MoneyText";
import { Button } from "#/components/ui/button";
import { CONTROL } from "#/components/ui/control";
import { Input } from "#/components/ui/input";
import { completeLines, type TypedLine } from "#/features/invoices/typedInvoice";
import { VAT_CATEGORY_NAMES } from "#/texts/catalog";

type Props = {
	lines: TypedLine[];
	currency: Currency;
	/** Lines counted by the API, by their keys. */
	counted: Map<number, PreviewInvoiceLineResponse>;
	/** The amounts are older than what is typed. */
	outdated: boolean;
	onChange: (lines: TypedLine[]) => void;
	onRemove: (line: TypedLine) => void;
	/** By the names of the fields. */
	errors: Partial<Record<string, string>>;
};

/** One list for every width, because a field must not be on the page twice. */
const ROW =
	"grid gap-x-3 gap-y-1.5 grid-cols-2 @4xl:grid-cols-[minmax(0,1fr)_9rem_6rem_8rem_11rem_2rem]";

export function InvoiceLinesField({ lines, onChange, ...common }: Props) {
	return (
		<div className="@container border-t border-line">
			<div
				aria-hidden
				className={`${ROW} border-b border-line py-2 text-xs font-semibold text-muted-foreground @max-4xl:hidden`}
			>
				<span>Name</span>
				<span>VAT category</span>
				<span className="text-right">Quantity</span>
				<span className="text-right">Net unit price</span>
				<span className="text-right">Net and gross</span>
			</div>
			<ul aria-label="Lines">
				{lines.map((line, i) => (
					<Line
						key={line.key}
						{...common}
						line={line}
						index={i}
						onChange={(change) =>
							onChange(lines.map((other) => (other === line ? { ...line, ...change } : other)))
						}
					/>
				))}
			</ul>
		</div>
	);
}

type LineProps = Omit<Props, "lines" | "onChange"> & {
	line: TypedLine;
	index: number;
	onChange: (change: Partial<TypedLine>) => void;
};

function Line({ line, index, currency, counted, outdated, onChange, onRemove, errors }: LineProps) {
	const id = useId();
	const count = counted.get(line.key);
	/** An amount of what was typed before the mistake would be misleading. */
	const complete = completeLines([line], currency).length > 0;
	const fields = ["name", "vatCategory", "quantity", "unitPrice"] as const;
	const errorOf = (field: (typeof fields)[number]) => errors[`lines[${index}].${field}`];
	/** What connects a control with its label and error, and with the request. */
	const control = (field: (typeof fields)[number]) => ({
		id: `${id}-${field}`,
		name: `lines[${index}].${field}`,
		"aria-invalid": errorOf(field) ? (true as const) : undefined,
		"aria-describedby": errorOf(field) ? `${id}-${field}-text` : undefined,
	});
	const label = (field: (typeof fields)[number], text: string) => (
		<label htmlFor={`${id}-${field}`} className="text-sm @4xl:sr-only">
			{text}
			<span className="sr-only"> of line {index + 1}</span>
		</label>
	);

	return (
		<li className={`${ROW} relative border-b py-2.5 @4xl:items-center`}>
			<div className="col-span-full grid gap-1 @4xl:col-span-1">
				{label("name", "Name")}
				<Input
					{...control("name")}
					autoComplete="off"
					value={line.name}
					onChange={(event) => onChange({ name: event.target.value })}
				/>
			</div>
			<div className="col-span-full grid gap-1 @4xl:col-span-1">
				{label("vatCategory", "VAT category")}
				<select
					{...control("vatCategory")}
					className={`${CONTROL} h-8 px-2`}
					value={line.vatCategory}
					onChange={(event) => onChange({ vatCategory: event.target.value as VatCategory })}
				>
					{Object.entries(VAT_CATEGORY_NAMES).map(([value, name]) => (
						<option key={value} value={value}>
							{name}
						</option>
					))}
				</select>
			</div>
			<div className="grid gap-1">
				{label("quantity", "Quantity")}
				<Input
					{...control("quantity")}
					inputMode="numeric"
					autoComplete="off"
					className="text-right"
					value={line.quantity}
					onChange={(event) => onChange({ quantity: event.target.value })}
				/>
			</div>
			<div className="grid gap-1">
				{label("unitPrice", "Net unit price")}
				<Input
					{...control("unitPrice")}
					inputMode="decimal"
					autoComplete="off"
					className="text-right"
					value={line.unitPrice}
					onChange={(event) => onChange({ unitPrice: event.target.value })}
				/>
			</div>
			<div
				className={`col-span-full flex flex-wrap justify-end gap-x-4 @4xl:col-span-1 @4xl:grid @4xl:justify-items-end ${outdated ? "opacity-60" : ""}`}
			>
				{count && complete ? (
					<>
						<span className="font-semibold">
							<span className="@4xl:sr-only">Net </span>
							<MoneyText value={count.net} />
						</span>
						<span className="text-sm">
							Gross <MoneyText value={count.gross} />
						</span>
					</>
				) : (
					"–"
				)}
			</div>
			<Button
				variant="ghost"
				size="icon"
				aria-label={`Remove line ${index + 1}`}
				className="absolute top-0.5 right-0 @4xl:static"
				onClick={() => onRemove(line)}
			>
				<X aria-hidden />
			</Button>
			{fields.some(errorOf) && (
				<div className="col-span-full grid gap-1 text-sm font-medium text-destructive">
					{fields.map(
						(field) =>
							errorOf(field) && (
								<p key={field} id={`${id}-${field}-text`}>
									{FIELD_NAMES[field]}: {errorOf(field)}
								</p>
							),
					)}
				</div>
			)}
		</li>
	);
}

/** The errors of a line are together, so each says what it is about. */
const FIELD_NAMES = {
	name: "Name",
	vatCategory: "VAT category",
	quantity: "Quantity",
	unitPrice: "Net unit price",
};
