import type { Problem } from "#/api/generated/models";

/** A refusal or a failure of the API. Without a code the request was not refused, it failed. */
export class ApiError extends Error {
	readonly status: number;
	readonly problem: Problem | null;

	constructor(status: number, problem: Problem | null) {
		super(problem?.code ?? `The API answered ${status}`);
		this.name = "ApiError";
		this.status = status;
		this.problem = problem;
	}

	get code() {
		return this.problem?.code;
	}

	get fieldErrors() {
		return this.problem?.errors ?? [];
	}
}
