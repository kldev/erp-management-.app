import type { InvoiceLineResponse } from "#/api/generated/models";
import { groupThousands, MoneyText } from "#/components/MoneyText";
import { PercentText } from "#/components/PercentText";
import { Section } from "#/components/Section";
import { Table } from "#/components/Table";
import { VatRateText } from "#/features/invoices/VatRateText";

type Props = { lines: InvoiceLineResponse[] };

const RIGHT = "text-right";

export function InvoiceLines({ lines }: Props) {
	// Lines have no identifiers. They are only replaced all together.
	const numbered = lines.map((line, index) => ({ ...line, position: index + 1 }));
	return (
		<Section title="Lines">
			<div>
				<LineTable lines={numbered} />
				<LineCards lines={numbered} />
			</div>
		</Section>
	);
}

type Numbered = { lines: (InvoiceLineResponse & { position: number })[] };

/** Next to the menu all these amounts fit only on a large screen. */
function LineTable({ lines }: Numbered) {
	return (
		<div className="max-lg:hidden">
			<Table
				label="Lines"
				head={[
					"Name",
					{ name: "Quantity", className: RIGHT },
					{ name: "Unit price", className: RIGHT },
					{ name: "Net", className: RIGHT },
					{ name: "Rate", className: RIGHT },
					{ name: "VAT", className: RIGHT },
					{ name: "Gross", className: RIGHT },
				]}
			>
				{lines.map((line) => (
					<tr key={line.position} className="align-top">
						<td className="w-full min-w-20 wrap-anywhere">
							<LineName line={line} />
						</td>
						<td className={RIGHT}>{groupThousands(String(line.quantity))}</td>
						<td className={RIGHT}>
							<MoneyText value={line.unitPrice} />
							<Discount line={line} />
						</td>
						<td className={RIGHT}>
							<MoneyText value={line.net} />
						</td>
						<td className={RIGHT}>
							<VatRateText value={line.vatRate} />
						</td>
						<td className={RIGHT}>
							<MoneyText value={line.vat} />
						</td>
						<td className={RIGHT}>
							<MoneyText value={line.gross} />
						</td>
					</tr>
				))}
			</Table>
		</div>
	);
}

function LineCards({ lines }: Numbered) {
	return (
		<ul aria-label="Lines" className="border-t border-line lg:hidden">
			{lines.map((line) => (
				<li key={line.position} className="grid gap-0.5 border-b py-2.5">
					<LineName line={line} />
					<div className="flex flex-wrap justify-between gap-x-3">
						<span>
							{groupThousands(String(line.quantity))} × <MoneyText value={line.unitPrice} />
						</span>
						<span className="ml-auto">
							Net <MoneyText value={line.net} />
						</span>
					</div>
					<Discount line={line} />
					<div className="flex flex-wrap justify-between gap-x-3">
						<span className="text-muted-foreground">
							VAT <VatRateText value={line.vatRate} />, <MoneyText value={line.vat} />
						</span>
						<span className="ml-auto font-semibold">
							Gross <MoneyText value={line.gross} />
						</span>
					</div>
				</li>
			))}
		</ul>
	);
}

function LineName({ line: { name, sku } }: { line: InvoiceLineResponse }) {
	return (
		<div className="grid wrap-anywhere">
			<span className="font-semibold">{name}</span>
			{sku && <span className="text-muted-foreground">{sku}</span>}
		</div>
	);
}

/** Only lines of an order can have one, and most have none, so it gets no column. */
function Discount({ line: { discount } }: { line: InvoiceLineResponse }) {
	return (
		Number(discount) > 0 && (
			<div className="whitespace-nowrap text-muted-foreground">
				Discount <PercentText value={discount} />
			</div>
		)
	);
}
