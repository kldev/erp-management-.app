import { X } from "lucide-react";
import { useId } from "react";
import type { Currency, PreviewPurchaseLineResponse } from "#/api/generated/models";
import { MoneyText } from "#/components/MoneyText";
import { Button } from "#/components/ui/button";
import { Input } from "#/components/ui/input";
import { completeLines, type TypedLine } from "#/features/purchases/typedPurchase";

type Props = {
	lines: TypedLine[];
	currency: Currency;
	/** Lines counted by the API, by the product. */
	counted: Map<string, PreviewPurchaseLineResponse>;
	/** The amounts are older than what is typed. */
	outdated: boolean;
	onChange: (lines: TypedLine[]) => void;
	onRemove: (line: TypedLine) => void;
	/** By the names of the fields. */
	errors: Partial<Record<string, string>>;
};

/** One list for every width, because a field must not be on the page twice. */
const ROW =
	"grid gap-x-3 gap-y-1.5 grid-cols-[6rem_8rem_minmax(0,1fr)] @3xl:grid-cols-[minmax(0,1fr)_6rem_8rem_9rem_2rem]";

export function PurchaseLinesField({ lines, onChange, errors, ...common }: Props) {
	return (
		<div className="@container border-t border-line">
			<div
				aria-hidden
				className={`${ROW} border-b border-line py-2 text-xs font-semibold text-muted-foreground @max-3xl:hidden`}
			>
				<span>Product</span>
				<span className="text-right">Quantity</span>
				<span className="text-right">Net unit price</span>
				<span className="text-right">Net</span>
			</div>
			<ul aria-label="Products">
				{lines.map((line, i) => (
					<Line
						key={line.product.id}
						{...common}
						line={line}
						name={`lines[${i}]`}
						onChange={(change) =>
							onChange(lines.map((other) => (other === line ? { ...line, ...change } : other)))
						}
						quantityError={errors[`lines[${i}].quantity`]}
						costError={errors[`lines[${i}].unitCost`]}
					/>
				))}
			</ul>
		</div>
	);
}

type LineProps = Pick<Props, "currency" | "counted" | "outdated" | "onRemove"> & {
	line: TypedLine;
	/** As in the request. */
	name: string;
	onChange: (change: Partial<TypedLine>) => void;
	quantityError: string | undefined;
	costError: string | undefined;
};

function Line({
	line,
	name,
	currency,
	counted,
	outdated,
	onChange,
	onRemove,
	...errors
}: LineProps) {
	const id = useId();
	const { quantityError, costError } = errors;
	const { product, quantity, unitCost } = line;
	const count = counted.get(product.id);
	const { active } = count ?? product;
	/** An amount of what was typed before the mistake would be misleading. */
	const complete = completeLines([line], currency).length > 0;

	return (
		<li className={`${ROW} relative border-b py-2.5 @3xl:items-center`}>
			<div className="col-span-full grid pr-10 @3xl:col-span-1 @3xl:pr-0">
				<span className="font-semibold wrap-anywhere">{product.name}</span>
				<span className="text-sm wrap-anywhere text-muted-foreground">{product.sku}</span>
			</div>
			<div className="grid gap-1">
				<label htmlFor={`${id}-quantity`} className="text-sm @3xl:sr-only">
					Quantity<span className="sr-only"> of {product.name}</span>
				</label>
				<Input
					id={`${id}-quantity`}
					name={`${name}.quantity`}
					inputMode="numeric"
					autoComplete="off"
					className="text-right"
					value={quantity}
					onChange={(event) => onChange({ quantity: event.target.value })}
					aria-invalid={quantityError ? true : undefined}
					aria-describedby={quantityError ? `${id}-quantity-text` : undefined}
				/>
			</div>
			<div className="grid gap-1">
				<label htmlFor={`${id}-cost`} className="text-sm @3xl:sr-only">
					Net unit price<span className="sr-only"> of {product.name}</span>
				</label>
				<Input
					id={`${id}-cost`}
					name={`${name}.unitCost`}
					inputMode="decimal"
					autoComplete="off"
					className="text-right"
					value={unitCost}
					onChange={(event) => onChange({ unitCost: event.target.value })}
					aria-invalid={costError ? true : undefined}
					aria-describedby={costError ? `${id}-cost-text` : undefined}
				/>
			</div>
			<div className="col-span-full text-right font-semibold @sm:col-span-1 @sm:self-end @sm:pb-1.5 @3xl:self-auto @3xl:pb-0">
				<span className="sr-only">Net </span>
				<span className={outdated ? "opacity-60" : undefined}>
					{count && complete ? <MoneyText value={count.net} /> : "–"}
				</span>
			</div>
			<Button
				variant="ghost"
				size="icon"
				aria-label={`Remove ${product.name}`}
				className="absolute top-1.5 right-0 @3xl:static"
				onClick={() => onRemove(line)}
			>
				<X aria-hidden />
			</Button>
			{(!active || quantityError || costError) && (
				<div className="col-span-full grid gap-1 text-sm font-medium text-destructive">
					{!active && <p>This product is no longer sold. Remove it.</p>}
					{quantityError && <p id={`${id}-quantity-text`}>Quantity: {quantityError}</p>}
					{costError && <p id={`${id}-cost-text`}>Net unit price: {costError}</p>}
				</div>
			)}
		</li>
	);
}
