import { useForm } from "@tanstack/react-form";
import { Link, useNavigate } from "@tanstack/react-router";
import { CircleCheck } from "lucide-react";
import { useRef } from "react";
import { placeErrors } from "#/api/placeErrors";
import { ErrorAlert } from "#/components/ErrorAlert";
import { SubmitButton } from "#/components/SubmitButton";
import { TextField } from "#/components/TextField";
import { Alert, AlertTitle } from "#/components/ui/alert";
import { Button } from "#/components/ui/button";
import { AuthLayout } from "#/features/auth/AuthLayout";
import { useChangePassword, useMe, useSignOut } from "#/features/auth/authQueries";
import { newPasswordSchema } from "#/features/auth/schemas";

const FIELDS = [
	{ name: "currentPassword", label: "Current password", autoComplete: "current-password" },
	{ name: "newPassword", label: "New password", autoComplete: "new-password" },
	{ name: "repeatedPassword", label: "Repeat new password", autoComplete: "new-password" },
] as const;

const EMPTY = { currentPassword: "", newPassword: "", repeatedPassword: "" };

export function ChangePasswordPage({ returnTo }: { returnTo: string }) {
	const me = useMe();
	const navigate = useNavigate();
	const change = useChangePassword();
	const signOut = useSignOut();
	const element = useRef<HTMLFormElement>(null);
	const refused = placeErrors(change.error, ["currentPassword", "newPassword"]);

	const focus = (name: string) =>
		element.current?.querySelector<HTMLInputElement>(`[name="${name}"]`)?.focus();

	const form = useForm({
		defaultValues: EMPTY,
		validators: { onSubmit: newPasswordSchema },
		onSubmitInvalid: ({ formApi }) => {
			const first = FIELDS.find(({ name }) => !formApi.getFieldMeta(name)?.isValid);
			focus(first?.name ?? "");
		},
		onSubmit: async ({ value: { currentPassword, newPassword }, formApi }) => {
			try {
				await change.mutateAsync({ currentPassword, newPassword });
			} catch (error) {
				focus(placeErrors(error, ["currentPassword", "newPassword"]).first ?? "");
				return;
			}
			formApi.reset();
			if (me.mustChangePassword) {
				await navigate({ href: returnTo, replace: true });
			}
		},
	});

	return (
		<AuthLayout>
			<h1 className="text-3xl">
				{me.mustChangePassword ? "Choose your own password" : "Change password"}
			</h1>
			{me.mustChangePassword && <p>The one you have is temporary. Change it to continue.</p>}
			{change.isSuccess && !me.mustChangePassword && (
				<Alert role="status" className="bg-accent px-4 py-3">
					<CircleCheck aria-hidden />
					<AlertTitle>Your password has been changed. Your other sessions have ended.</AlertTitle>
				</Alert>
			)}
			{refused.rest != null && <ErrorAlert error={refused.rest} />}
			{signOut.error && <ErrorAlert error={signOut.error} />}
			{/* Sent before the script loads, a form without a method would put the passwords in the address. */}
			<form
				ref={element}
				method="post"
				noValidate
				className="grid gap-4"
				onSubmit={(event) => {
					event.preventDefault();
					// Text typed before the script loaded is only in the fields.
					const typed = new FormData(event.currentTarget);
					for (const { name } of FIELDS) {
						form.setFieldValue(name, String(typed.get(name)));
					}
					form.handleSubmit();
				}}
			>
				{/* Tells a password manager whose password this is. */}
				<input type="text" autoComplete="username" value={me.email} readOnly hidden />
				{FIELDS.map(({ name, label, autoComplete }) => (
					<form.Field key={name} name={name}>
						{(field) => (
							<TextField
								label={label}
								type="password"
								className="h-10"
								name={name}
								autoComplete={autoComplete}
								value={field.state.value}
								onChange={(event) => field.handleChange(event.target.value)}
								error={
									field.state.meta.errors[0]?.message ??
									(name === "repeatedPassword" ? undefined : refused.texts[name])
								}
							/>
						)}
					</form.Field>
				))}
				<form.Subscribe selector={(state) => state.isSubmitting}>
					{(saving) => (
						<SubmitButton size="lg" saving={saving}>
							Change password
						</SubmitButton>
					)}
				</form.Subscribe>
			</form>
			{me.mustChangePassword ? (
				<Button
					variant="link"
					className="justify-self-start px-0"
					disabled={signOut.isPending}
					onClick={() => signOut.mutate()}
				>
					Sign out
				</Button>
			) : (
				<Link to="/" className="justify-self-start font-medium text-primary hover:underline">
					Back to the application
				</Link>
			)}
		</AuthLayout>
	);
}
