import type { ReactNode } from "react";
import type { Role } from "#/api/generated/models";

type Props = {
	role: Role;
	/** All chosen roles. */
	value: Role[];
	onChange: (roles: Role[]) => void;
	disabled?: boolean;
	className: string;
	/** The name and the hint. */
	children: ReactNode;
};

export function RoleChoice({ role, value, onChange, disabled, className, children }: Props) {
	return (
		<label className={className}>
			<input
				type="checkbox"
				name="roles"
				className="mt-0.5 size-4 shrink-0 accent-primary"
				disabled={disabled}
				checked={value.includes(role)}
				onChange={(event) =>
					onChange(
						event.target.checked ? [...value, role] : value.filter((chosen) => chosen !== role),
					)
				}
			/>
			{children}
		</label>
	);
}
