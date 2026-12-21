import { Eye, EyeOff } from "lucide-react";
import { useState } from "react";
import { TextField } from "#/components/TextField";
import { Button } from "#/components/ui/button";

type Props = { value: string; onChange: (value: string) => void; error?: string };

/** The administrator tells the password to the person, so it can be shown. */
export function TemporaryPasswordField({ value, onChange, error }: Props) {
	const [shown, setShown] = useState(false);
	return (
		<TextField
			label="Temporary password"
			hint="Give it in person. It has to be changed at the first sign-in."
			name="temporaryPassword"
			type={shown ? "text" : "password"}
			// Otherwise the browser would offer the password of the administrator.
			autoComplete="new-password"
			spellCheck={false}
			value={value}
			onChange={(event) => onChange(event.target.value)}
			error={error}
			button={
				<Button
					variant="outline"
					size="icon"
					aria-label="Show password"
					aria-pressed={shown}
					onClick={() => setShown(!shown)}
				>
					{shown ? <EyeOff aria-hidden /> : <Eye aria-hidden />}
				</Button>
			}
		/>
	);
}
