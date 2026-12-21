import { useQuery } from "@tanstack/react-query";
import { LoaderCircle, Plus } from "lucide-react";
import { useRef, useState } from "react";
import type { CategoryResponse } from "#/api/generated/models";
import { isStale } from "#/api/placeErrors";
import { ActiveMark } from "#/components/ActiveMark";
import { DataState } from "#/components/DataState";
import { ErrorAlert } from "#/components/ErrorAlert";
import { Page } from "#/components/Page";
import { StaleNotice } from "#/components/StaleNotice";
import { SuccessAlert } from "#/components/SuccessAlert";
import { Table } from "#/components/Table";
import { Button } from "#/components/ui/button";
import { useCan } from "#/features/auth/authQueries";
import { CategoryDialog } from "#/features/catalog/CategoryDialog";
import {
	categoriesQuery,
	useChangeCategoryActive,
	useCreateCategory,
	useRenameCategory,
} from "#/features/catalog/catalogQueries";

export function CategoriesPage() {
	const categories = useQuery(categoriesQuery);
	const canManage = useCan("catalog.manage");
	const [created, setCreated] = useState<string>();
	/** Why the status of some category has not changed. */
	const [failure, setFailure] = useState<unknown>();

	const actions: ActionsProps = {
		onFailure: setFailure,
		onLoad: async () => {
			const { data, isError } = await categories.refetch();
			return isError ? undefined : data;
		},
	};

	return (
		<Page
			title="Categories"
			actions={
				canManage && (
					<NewCategory
						onOpen={() => setCreated(undefined)}
						onCreated={(name) => setCreated(name)}
					/>
				)
			}
		>
			{created !== undefined && (
				<SuccessAlert>The category {created} has been created.</SuccessAlert>
			)}
			{isStale(failure) ? (
				<StaleNotice
					typed={false}
					loading={categories.isFetching}
					onLoad={async () => {
						if (await actions.onLoad()) {
							setFailure(undefined);
						}
					}}
				/>
			) : (
				failure != null && <ErrorAlert error={failure} />
			)}
			<DataState
				query={categories}
				isEmpty={(rows) => rows.length === 0}
				empty="There are no categories yet. Every product needs one."
			>
				{(rows) => (
					// On a wide screen the buttons would be too far from the names.
					<div className="max-w-268">
						<Table label="Categories" head={["Name", "Status", ...(canManage ? ["Actions"] : [])]}>
							{rows.map((category) => (
								<tr key={category.id}>
									<td className="w-full wrap-anywhere">{category.name}</td>
									<td>
										<ActiveMark active={category.active} />
									</td>
									{canManage && (
										<td>
											<CategoryActions category={category} {...actions} />
										</td>
									)}
								</tr>
							))}
						</Table>
						<ul aria-label="Categories" className="border-t border-line md:hidden">
							{rows.map((category) => (
								<li key={category.id} className="grid gap-2 border-b py-2.5">
									<div className="flex items-start justify-between gap-3">
										<span className="font-semibold wrap-anywhere">{category.name}</span>
										<ActiveMark active={category.active} />
									</div>
									{canManage && <CategoryActions category={category} {...actions} />}
								</li>
							))}
						</ul>
					</div>
				)}
			</DataState>
		</Page>
	);
}

type NewCategoryProps = { onOpen: () => void; onCreated: (name: string) => void };

function NewCategory({ onOpen, onCreated }: NewCategoryProps) {
	const create = useCreateCategory();
	return (
		<CategoryDialog
			trigger={
				<Button>
					<Plus aria-hidden />
					New category
				</Button>
			}
			title="New category"
			discardTitle="Discard the new category?"
			submit="Create category"
			name=""
			change={create}
			onOpen={onOpen}
			onSave={async (name) => {
				await create.mutateAsync({ name });
				onCreated(name);
			}}
		/>
	);
}

type ActionsProps = {
	/** Nothing when the change starts, so an old message disappears. */
	onFailure: (error: unknown) => void;
	onLoad: () => Promise<CategoryResponse[] | undefined>;
};

function CategoryActions({
	category,
	onFailure,
	onLoad,
}: ActionsProps & { category: CategoryResponse }) {
	const { id, name, active, version } = category;
	const rename = useRenameCategory(id);
	const change = useChangeCategoryActive(id);
	/** The version the person saw when the window opened. The list behind it may already be newer. */
	const seen = useRef(version);

	const changeActive = async () => {
		onFailure(undefined);
		try {
			await change.mutateAsync({ active: !active, version });
		} catch (error) {
			onFailure(error);
		}
	};

	return (
		<div className="flex gap-2">
			<CategoryDialog
				trigger={
					<Button variant="outline" size="sm" disabled={change.isPending} focusableWhenDisabled>
						Rename<span className="sr-only"> {name}</span>
					</Button>
				}
				title="Rename category"
				discardTitle="Discard the new name?"
				submit="Save name"
				name={name}
				change={rename}
				onOpen={() => {
					seen.current = version;
				}}
				onSave={(newName) => rename.mutateAsync({ name: newName, version: seen.current })}
				onLoad={async () => {
					const newest = (await onLoad())?.find((other) => other.id === id);
					if (newest) {
						seen.current = newest.version;
					}
					return newest?.name;
				}}
			/>
			{/* One button for both, so it keeps the focus after the change. */}
			<Button
				variant="outline"
				size="sm"
				disabled={change.isPending}
				aria-busy={change.isPending}
				focusableWhenDisabled
				onClick={changeActive}
			>
				{change.isPending && <LoaderCircle className="animate-spin" aria-hidden />}
				{active ? "Deactivate" : "Activate"}
				<span className="sr-only"> {name}</span>
			</Button>
		</div>
	);
}
