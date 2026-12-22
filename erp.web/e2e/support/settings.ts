/** Other ports than in local development, so both can run at once. */
export const API_URL = "http://127.0.0.1:18080";
export const FAKES_URL = "http://127.0.0.1:18090";
export const WEB_URL = "http://localhost:13000";

/** The first account of the empty database, which disappears after the tests. */
export const ADMIN = { email: "admin@example.com", password: "admin-of-tests" };
