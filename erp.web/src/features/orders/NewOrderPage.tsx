import { useState } from "react";
import type { CustomerResponse, ProductResponse } from "#/api/generated/models";
import { Page } from "#/components/Page";
import { ProductChoice } from "#/features/catalog/ProductChoice";
import { CustomerChoice } from "#/features/customers/CustomerChoice";

export function NewOrderPage() {
	const [customer, setCustomer] = useState<CustomerResponse | null>(null);
	const [products, setProducts] = useState<ProductResponse[]>([]);
	return (
		<Page title="New order">
			<div className="grid max-w-160 gap-4">
				<CustomerChoice value={customer} onChoose={setCustomer} />
				<ProductChoice
					label="Add product"
					onChoose={(product) => setProducts((before) => [...before, product])}
				/>
				<ul aria-label="Products">
					{products.map(({ id, name }) => (
						<li key={id}>{name}</li>
					))}
				</ul>
			</div>
		</Page>
	);
}
