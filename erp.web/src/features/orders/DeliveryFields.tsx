import { type ReactNode, useId } from "react";
import { AddressText } from "#/components/AddressText";
import { CountryField } from "#/components/CountryField";
import { TextField } from "#/components/TextField";
import {
	type DeliveryChoice,
	deliveryCountries,
	deliveryOf,
	isTooFar,
	type NewOrder,
	type TypedAddress,
} from "#/features/orders/newOrder";

type Props = {
	values: NewOrder;
	onChange: (change: Partial<NewOrder>) => void;
	/** By the names of the fields. */
	errors: Partial<Record<string, string>>;
};

export function DeliveryFields({ values, onChange, errors }: Props) {
	const id = useId();
	const { customer, address } = values;
	const chosen = deliveryOf(values);
	const tooFar = isTooFar(customer);
	const countries = deliveryCountries(customer);
	const inEu = countries.length > 1;
	const error = errors.delivery;
	const choice = (value: DeliveryChoice) => ({
		value,
		checked: chosen === value,
		onChoose: () => onChange({ delivery: value }),
	});
	const field = (name: Exclude<keyof TypedAddress, "country">) => ({
		name: `deliveryAddress.${name}`,
		autoComplete: "off",
		value: address[name],
		onChange: (event: { target: { value: string } }) =>
			onChange({ address: { ...address, [name]: event.target.value } }),
		error: errors[`deliveryAddress.${name}`],
	});

	return (
		<>
			<fieldset
				aria-label="Delivery"
				aria-describedby={error && `${id}-error`}
				className="@container min-w-0"
			>
				<div className="grid gap-x-2 gap-y-1.5 @md:grid-cols-[9rem_1fr] @md:*:not-first:col-start-2">
					<span aria-hidden className="text-sm leading-none font-medium">
						Delivery
					</span>
					<div className="grid gap-2.5 @md:-mt-1">
						<Choice {...choice("customer")} name="Address of the customer" disabled={tooFar}>
							{tooFar
								? inEu
									? "It is outside the EU, and we deliver only in the EU."
									: "It is outside Poland, and we deliver to private persons only in Poland."
								: customer && <AddressText value={customer.address} />}
						</Choice>
						<Choice
							{...choice("other")}
							name={inEu ? "Another address in the EU" : "Another address in Poland"}
						/>
						<Choice {...choice("pickup")} name="Pickup from our warehouse" />
					</div>
					{error && (
						<p id={`${id}-error`} className="text-sm font-medium text-destructive">
							{error}
						</p>
					)}
				</div>
			</fieldset>
			{chosen === "other" && (
				<>
					<TextField label="Street" hint="With the number of the building" {...field("street")} />
					<TextField label="Postal code" {...field("postalCode")} />
					<TextField label="City" {...field("city")} />
					{inEu && (
						<CountryField
							label="Country"
							name="deliveryAddress.country"
							value={address.country}
							among={countries}
							onChange={(country) => onChange({ address: { ...address, country } })}
							error={errors["deliveryAddress.country"]}
						/>
					)}
				</>
			)}
		</>
	);
}

type ChoiceProps = {
	value: DeliveryChoice;
	name: string;
	checked: boolean;
	disabled?: boolean;
	onChoose: () => void;
	children?: ReactNode;
};

function Choice({ value, name, checked, disabled, onChoose, children }: ChoiceProps) {
	const id = useId();
	return (
		<div className="flex gap-2.5 leading-snug">
			<input
				id={id}
				type="radio"
				name="delivery"
				value={value}
				checked={checked}
				disabled={disabled}
				onChange={onChoose}
				aria-describedby={children ? `${id}-more` : undefined}
				className="mt-0.5 size-4 shrink-0 accent-primary"
			/>
			<div className="min-w-0">
				<label htmlFor={id} className={disabled ? "text-muted-foreground" : undefined}>
					{name}
				</label>
				{children && (
					<div id={`${id}-more`} className="text-sm wrap-anywhere text-muted-foreground">
						{children}
					</div>
				)}
			</div>
		</div>
	);
}
