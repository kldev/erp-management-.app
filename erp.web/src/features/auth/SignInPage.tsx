import { useForm } from "@tanstack/react-form";
import { useNavigate } from "@tanstack/react-router";
import { Info } from "lucide-react";
import { useRef } from "react";
import { ErrorAlert } from "#/components/ErrorAlert";
import { SubmitButton } from "#/components/SubmitButton";
import { TextField } from "#/components/TextField";
import { Alert, AlertTitle } from "#/components/ui/alert";
import { AuthLayout } from "#/features/auth/AuthLayout";
import { useSignIn } from "#/features/auth/authQueries";
import { signInSchema } from "#/features/auth/schemas";
import { refusalText } from "#/texts/refusals";

// Saves typing during local work. A production build drops the branch together with the values.
const FILLED_IN = import.meta.env.DEV
	? {
			email: String(import.meta.env.VITE_SIGN_IN_EMAIL ?? ""),
			password: String(import.meta.env.VITE_SIGN_IN_PASSWORD ?? ""),
		}
	: { email: "", password: "" };

type Props = { returnTo: string; expired: boolean };

export function SignInPage({ returnTo, expired }: Props) {
	const navigate = useNavigate();
	const signIn = useSignIn();
	const password = useRef<HTMLInputElement>(null);
	const form = useForm({
		defaultValues: FILLED_IN,
		validators: { onSubmit: signInSchema },
		onSubmit: async ({ value, formApi }) => {
			try {
				await signIn.mutateAsync(value);
			} catch {
				formApi.setFieldValue("password", "");
				password.current?.focus();
				return;
			}
			await navigate({ href: returnTo, replace: true });
		},
	});

	return (
		<AuthLayout>
			<h1 className="text-3xl">Sign in</h1>
			{signIn.error ? (
				<ErrorAlert error={signIn.error} />
			) : (
				expired && (
					<Alert role="status" className="bg-accent px-4 py-3">
						<Info aria-hidden />
						<AlertTitle>Your session has ended. Sign in to continue.</AlertTitle>
					</Alert>
				)
			)}
			{/* Sent before the script loads, a form without a method would put the password in the address. */}
			<form
				method="post"
				noValidate
				className="grid gap-4"
				onSubmit={(event) => {
					event.preventDefault();
					// Text typed or filled in by the browser before the script loaded is only in the fields.
					const typed = new FormData(event.currentTarget);
					form.setFieldValue("email", String(typed.get("email")));
					form.setFieldValue("password", String(typed.get("password")));
					form.handleSubmit();
				}}
			>
				<form.Field name="email">
					{(field) => (
						<TextField
							label="E-mail"
							type="email"
							className="h-10"
							name={field.name}
							autoComplete="username"
							autoFocus
							value={field.state.value}
							onChange={(event) => field.handleChange(event.target.value)}
							error={field.state.meta.isValid ? undefined : refusalText("general.required")}
						/>
					)}
				</form.Field>
				<form.Field name="password">
					{(field) => (
						<TextField
							ref={password}
							label="Password"
							type="password"
							className="h-10"
							name={field.name}
							autoComplete="current-password"
							value={field.state.value}
							onChange={(event) => field.handleChange(event.target.value)}
							error={field.state.meta.isValid ? undefined : refusalText("general.required")}
						/>
					)}
				</form.Field>
				<form.Subscribe selector={(state) => state.isSubmitting}>
					{(saving) => (
						<SubmitButton size="lg" saving={saving}>
							Sign in
						</SubmitButton>
					)}
				</form.Subscribe>
			</form>
			<p className="text-muted-foreground">
				Forgot your password? Ask an administrator for a temporary one.
			</p>
		</AuthLayout>
	);
}
