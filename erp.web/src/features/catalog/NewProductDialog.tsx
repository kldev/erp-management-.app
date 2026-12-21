import { useQuery } from "@tanstack/react-query";
import { Plus } from "lucide-react";
import { useRef } from "react";
import { ErrorAlert } from "#/components/ErrorAlert";
import { DialogBody, DialogButtons, FormDialog } from "#/components/FormDialog";
import { Button } from "#/components/ui/button";
import { categoriesQuery, useCreateProduct } from "#/features/catalog/catalogQueries";
import { ProductFields, placeProductErrors, useProductForm } from "#/features/catalog/ProductForm";
import type { ProductValues } from "#/features/catalog/schemas";

const EMPTY: ProductValues = {
	sku: "",
	name: "",
	description: "",
	categoryId: "",
	price: "",
	cost: "",
	vatCategory: "standard",
	lowStockThreshold: "0",
};

type Props = { onOpen: () => void; onCreated: (name: string) => void };

export function NewProductDialog({ onOpen, onCreated }: Props) {
	const create = useCreateProduct();
	return (
		<FormDialog
			trigger={
				<Button>
					<Plus aria-hidden />
					New product
				</Button>
			}
			title="New product"
			discardTitle="Discard the new product?"
			saving={create.isPending}
			onOpen={() => {
				create.reset();
				onOpen();
			}}
		>
			{(close) => (
				<NewProductForm
					create={create}
					onCreated={(name) => {
						close();
						onCreated(name);
					}}
				/>
			)}
		</FormDialog>
	);
}

type FormProps = {
	create: ReturnType<typeof useCreateProduct>;
	onCreated: (name: string) => void;
};

function NewProductForm({ create, onCreated }: FormProps) {
	const element = useRef<HTMLFormElement>(null);
	const categories = useQuery(categoriesQuery);
	const refused = placeProductErrors(create.error);
	const form = useProductForm(element, EMPTY, async (product) => {
		await create.mutateAsync(product);
		onCreated(product.name);
	});

	return (
		<form
			ref={element}
			noValidate
			className="flex min-h-0 flex-col"
			onSubmit={(event) => {
				event.preventDefault();
				form.handleSubmit();
			}}
		>
			<DialogBody>
				{refused.rest != null && <ErrorAlert error={refused.rest} />}
				{categories.error && <ErrorAlert error={categories.error} />}
				<ProductFields
					form={form}
					refused={refused.texts}
					categories={categories.data?.filter(({ active }) => active) ?? []}
				/>
			</DialogBody>
			{/* The mutation starts only after the validation, too late for a double click. */}
			<form.Subscribe selector={(state) => state.isSubmitting}>
				{(saving) => <DialogButtons saving={saving} submit="Create product" />}
			</form.Subscribe>
		</form>
	);
}
