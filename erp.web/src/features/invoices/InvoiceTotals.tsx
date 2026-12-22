import type { InvoiceTotalsResponse, VatSumResponse } from "#/api/generated/models";
import { MoneyText } from "#/components/MoneyText";
import { Section } from "#/components/Section";
import { Table } from "#/components/Table";
import { VatRateText } from "#/features/invoices/VatRateText";

/** Sums for each VAT rate and for the whole invoice. All of them come from the server. */
export function InvoiceTotals({ totals }: { totals: InvoiceTotalsResponse }) {
	return (
		<Section title="VAT summary">
			<div className="max-w-160">
				<TotalsTable totals={totals} />
				<TotalsList totals={totals} />
			</div>
		</Section>
	);
}

const keyOf = ({ vatRate, vatCountry, taxBasis }: VatSumResponse) =>
	`${vatRate} ${vatCountry} ${taxBasis}`;

type Sums = Pick<VatSumResponse, "net" | "vat" | "gross">;

function TotalsTable({ totals }: { totals: InvoiceTotalsResponse }) {
	return (
		<Table
			label="VAT summary"
			head={["Rate", ...["Net", "VAT", "Gross"].map((name) => ({ name, className: "text-right" }))]}
		>
			{totals.rates.map((rate) => (
				<tr key={keyOf(rate)}>
					<td>
						<VatRateText value={rate.vatRate} />
					</td>
					<SumCells sums={rate} />
				</tr>
			))}
			<tr className="font-semibold">
				<td>Total</td>
				<SumCells sums={totals} />
			</tr>
		</Table>
	);
}

function SumCells({ sums }: { sums: Sums }) {
	return [sums.net, sums.vat, sums.gross].map((value, index) => (
		<td key={["net", "vat", "gross"][index]} className="text-right">
			<MoneyText value={value} />
		</td>
	));
}

/** On a phone one amount under another. */
function TotalsList({ totals }: { totals: InvoiceTotalsResponse }) {
	return (
		<ul aria-label="VAT summary" className="border-t border-line md:hidden">
			{totals.rates.map((rate) => (
				<li key={keyOf(rate)} className="border-b py-2.5">
					<SumRows name={<VatRateText value={rate.vatRate} />} sums={rate} />
				</li>
			))}
			<li className="border-b py-2.5 font-semibold">
				<SumRows name="Total" sums={totals} />
			</li>
		</ul>
	);
}

function SumRows({ name, sums }: { name: React.ReactNode; sums: Sums }) {
	return (
		<div className="grid grid-cols-[1fr_auto_auto] gap-x-3 gap-y-0.5">
			<span className="row-span-3 font-semibold">{name}</span>
			<span>Net</span>
			<MoneyCell value={sums.net} />
			<span>VAT</span>
			<MoneyCell value={sums.vat} />
			<span>Gross</span>
			<MoneyCell value={sums.gross} />
		</div>
	);
}

function MoneyCell({ value }: { value: VatSumResponse["net"] }) {
	return (
		<span className="text-right">
			<MoneyText value={value} />
		</span>
	);
}
