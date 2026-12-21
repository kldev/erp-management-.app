import { useId } from "react";
import type { Role } from "#/api/generated/models";
import { RoleChoice } from "#/features/accounts/RoleChoice";
import { ROLE_HINTS, ROLE_NAMES } from "#/texts/roles";

type Props = { value: Role[]; onChange: (roles: Role[]) => void; error?: string };

export function RolesField({ value, onChange, error }: Props) {
	const id = useId();
	return (
		<fieldset
			className="@container"
			aria-labelledby={`${id}-name`}
			aria-describedby={error && `${id}-error`}
		>
			<div className="grid gap-x-2 gap-y-2 @md:grid-cols-[9rem_1fr] @md:*:not-first:col-start-2">
				<span id={`${id}-name`} className="font-medium">
					Roles
				</span>
				<div className="grid gap-x-4 gap-y-2.5 @sm:grid-cols-2">
					{(Object.keys(ROLE_NAMES) as Role[]).map((role) => (
						<RoleChoice
							key={role}
							role={role}
							value={value}
							onChange={onChange}
							className="flex gap-2 leading-snug"
						>
							<span>
								<span className="block font-semibold">{ROLE_NAMES[role]}</span>
								<span className="text-muted-foreground">{ROLE_HINTS[role]}</span>
							</span>
						</RoleChoice>
					))}
				</div>
				{error && (
					<p id={`${id}-error`} className="font-medium text-destructive">
						{error}
					</p>
				)}
			</div>
		</fieldset>
	);
}
