import { TriangleAlert, X } from "lucide-react";
import { useId } from "react";
import type { Currency, PreviewLineResponse, ProductResponse } from "#/api/generated/models";
import { groupThousands, MoneyText } from "#/components/MoneyText";
import { Button } from "#/components/ui/button";
import { Input } from "#/components/ui/input";
import { completeLines, type TypedLine } from "#/features/orders/newOrder";
import { stockText } from "#/texts/refusals";

type Props = {
	lines: TypedLine[];
	currency: Currency;
	/** Lines counted by the API, by the product. */
	counted: Map<string, PreviewLineResponse>;
	/** The amounts are older than what is typed. */
	outdated: boolean;
	onChange: (lines: TypedLine[]) => void;
	onRemove: (product: ProductResponse) => void;
	/** By the names of the fields. */
	errors: Partial<Record<string, string>>;
};

/** One list for every width, because a field must not be on the page twice. */
const ROW =
	"grid gap-x-3 gap-y-1.5 grid-cols-[6rem_5rem_minmax(0,1fr)] @3xl:grid-cols-[minmax(0,1fr)_7.5rem_6rem_5rem_9rem_2rem]";

export function OrderLinesField({ lines, onChange, errors, ...common }: Props) {
	return (
		<div className="@container border-t border-line">
			<div
				aria-hidden
				className={`${ROW} border-b border-line py-2 text-xs font-semibold text-muted-foreground @max-3xl:hidden`}
			>
				<span>Product</span>
				<span className="text-right">Unit price</span>
				<span className="text-right">Quantity</span>
				<span className="text-right">Discount %</span>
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
						errors={[errors[`lines[${i}].quantity`], errors[`lines[${i}].discount`]]}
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
	/** Of the quantity and of the discount. */
	errors: [string | undefined, string | undefined];
};

function Line({ line, name, currency, counted, outdated, onChange, onRemove, errors }: LineProps) {
	const id = useId();
	const { product, quantity, discount } = line;
	const count = counted.get(product.id);
	const { stock, active } = count ?? product;
	/** The catalog knows only its own currency. */
	const unitPrice = count?.unitPrice ?? (product.price.currency === currency && product.price);
	const [quantityError, discountError] = errors;
	/** An amount of what was typed before the mistake would be misleading. */
	const complete = completeLines([line]).length > 0;
	// The person learns it before the API refuses.
	const short = /^\d+$/.test(quantity.trim()) && Number(quantity) > stock;
	const warning = quantityError ? undefined : short && stockText(stock);

	return (
		<li className={`${ROW} relative border-b py-2.5 @3xl:items-center`}>
			<div className="col-span-full grid pr-10 @3xl:col-span-1 @3xl:pr-0">
				<span className="font-semibold wrap-anywhere">{product.name}</span>
				<span className="flex flex-wrap gap-x-3 text-sm text-muted-foreground">
					<span className="wrap-anywhere">{product.sku}</span>
					<span>{groupThousands(String(stock))} in stock</span>
				</span>
			</div>
			<div className="col-span-full @3xl:col-span-1 @3xl:text-right">
				<span className="sr-only">Unit price </span>
				{unitPrice ? <MoneyText value={unitPrice} /> : "–"}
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
					aria-describedby={quantityError || warning ? `${id}-quantity-text` : undefined}
				/>
			</div>
			<div className="grid gap-1">
				<label htmlFor={`${id}-discount`} className="text-sm @3xl:sr-only">
					Discount %<span className="sr-only"> of {product.name}</span>
				</label>
				<Input
					id={`${id}-discount`}
					name={`${name}.discount`}
					inputMode="decimal"
					autoComplete="off"
					className="text-right"
					value={discount}
					onChange={(event) => onChange({ discount: event.target.value })}
					aria-invalid={discountError ? true : undefined}
					aria-describedby={discountError ? `${id}-discount-text` : undefined}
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
				onClick={() => onRemove(product)}
			>
				<X aria-hidden />
			</Button>
			{(!active || quantityError || warning || discountError) && (
				<div className="col-span-full grid gap-1 text-sm font-medium text-destructive">
					{!active && <p>This product is no longer sold. Remove it.</p>}
					{quantityError && <p id={`${id}-quantity-text`}>{quantityError}</p>}
					{warning && (
						<p id={`${id}-quantity-text`} className="flex items-center gap-1 text-pending">
							<TriangleAlert className="size-4 shrink-0" aria-hidden />
							{warning}
						</p>
					)}
					{discountError && <p id={`${id}-discount-text`}>{discountError}</p>}
				</div>
			)}
		</li>
	);
}
