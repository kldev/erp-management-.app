// What every scenario needs: people who are signed in, goods and customers to use, and the counting of answers.
import http from "k6/http";
import exec from "k6/execution";
import { sleep } from "k6";
import { Counter, Rate, Trend } from "k6/metrics";

const API = "http://api:8080";
const WEB = "http://web:3000";
const HEADERS = { Origin: __ENV.PUBLIC_ORIGIN, "Content-Type": "application/json" };

export const WARM_UP = Number(__ENV.WARM_UP || 10);
export const DURATION = Number(__ENV.DURATION || 60);

const times = {
    read: new Trend("read", true),
    write: new Trend("write", true),
    report: new Trend("report", true),
    page: new Trend("page", true),
};
const answers = new Counter("answers");
const errors = new Rate("errors");
const refusals = new Counter("refusals");

// Somebody else was faster. The person would see a message, and nothing is broken.
const EXPECTED = ["stock.not_enough", "general.stale_version"];

export const pick = (list) => list[Math.floor(Math.random() * list.length)];

/** From half to one and a half of the given time, so people do not work in step. */
export const think = (seconds) => sleep(seconds * (0.5 + Math.random()));

/**
 * Signs in all the people before the measurement, because checking a password is slow on purpose.
 * There are fewer accounts than people at once, so some accounts work on two computers.
 */
export function signInPeople(count) {
    const people = [];
    // The first account is the administrator, who is not a part of an ordinary day.
    for (let number = 0; people.length < count; number++) {
        const email = `user${String(2 + (number % 49)).padStart(2, "0")}@example.com`;
        const signedIn = http.post(
            `${API}/api/auth/sign-in`,
            JSON.stringify({ email, password: __ENV.PEOPLE_PASSWORD }),
            { headers: HEADERS },
        );
        if (signedIn.status !== 204) {
            exec.test.abort(`${email} cannot sign in: ${signedIn.status} ${signedIn.body}`);
        }
        const session = signedIn.cookies["erp.session"][0].value;
        // Otherwise k6 would send this cookie next to the one of the person.
        http.cookieJar().clear(API);
        const { roles } = http.get(`${API}/api/auth/me`, asPerson({ session })).json();
        const role = ["sales", "warehouse", "purchasing", "finance"].find((r) => roles.includes(r));
        if (role) {
            people.push({ session, role });
        }
    }
    return people;
}

/** Items from many pages of a list, so that people do not all ask for the same ones. */
export function collect(person, path, pages) {
    const items = [];
    for (let page = 0; page < pages; page++) {
        const answer = http.get(`${API}${path}&size=100&page=${page * 5}`, asPerson(person));
        if (answer.status !== 200) {
            exec.test.abort(`${path}: ${answer.status} ${answer.body}`);
        }
        items.push(...answer.json("items"));
    }
    return items;
}

/** The last step of a setup. The script that runs k6 waits for this line. */
export function startTheClock() {
    const from = Date.now() + WARM_UP * 1000;
    console.log("People are signed in");
    return { from, until: from + DURATION * 1000 };
}

function asPerson(person, name, headers = {}) {
    return {
        headers: { ...HEADERS, Cookie: `erp.session=${person.session}`, ...headers },
        // One name for all identifiers.
        tags: name ? { name } : {},
        timeout: "30s",
    };
}

/** Counts only answers from the measured time, without the warm-up. */
function count(kind, name, answer, clock) {
    const ok = answer.status >= 200 && answer.status < 300;
    const code = ok || !answer.body ? null : codeOf(answer);
    const now = Date.now();
    if (now >= clock.from && now < clock.until) {
        answers.add(1);
        errors.add(!ok && !EXPECTED.includes(code));
        if (ok) {
            times[kind].add(answer.timings.duration);
        } else {
            refusals.add(1, { code: code || String(answer.status) });
            if (!EXPECTED.includes(code)) {
                console.warn(`${name}: ${answer.status} ${code || answer.error}`);
            }
        }
    }
    return ok ? answer : null;
}

function codeOf(answer) {
    try {
        return answer.json("code");
    } catch {
        return null;
    }
}

export function read(person, clock, path, name = path) {
    return count("read", name, http.get(API + path, asPerson(person, name)), clock);
}

export function report(person, clock, path) {
    return count("report", path, http.get(API + path, asPerson(person)), clock);
}

export function write(person, clock, path, body, { name = path, key } = {}) {
    const params = asPerson(person, name, key ? { "Idempotency-Key": key } : {});
    return count("write", name, http.post(API + path, JSON.stringify(body), params), clock);
}

/** A whole page of the front end, which asks the API by itself. */
export function page(person, clock, path) {
    return count("page", path, http.get(WEB + path, asPerson(person)), clock);
}

export function uuid() {
    return "xxxxxxxx-xxxx-4xxx-8xxx-xxxxxxxxxxxx".replace(/x/g, () =>
        Math.floor(Math.random() * 16).toString(16),
    );
}

export const TREND_STATS = ["med", "p(95)", "max", "count"];

/** The result as a small table, instead of the long one of k6. */
export function summary(data) {
    const cell = (value, width) => String(value).padStart(width);
    const lines = ["", "           answers     p50 ms     p95 ms     max ms"];
    for (const kind of Object.keys(times)) {
        const values = data.metrics[kind]?.values;
        if (values?.count) {
            const numbers = [values.med, values["p(95)"], values.max].map((n) => cell(n.toFixed(0), 11));
            lines.push(kind.padEnd(8) + cell(values.count, 10) + numbers.join(""));
        }
    }
    const total = data.metrics.answers?.values.count ?? 0;
    const failed = data.metrics.errors?.values;
    lines.push("");
    lines.push(`${(total / DURATION).toFixed(1)} answers a second for ${DURATION} s`);
    lines.push(`errors   ${failed?.passes ?? 0} (${((failed?.rate ?? 0) * 100).toFixed(2)}%)`);
    lines.push(`refusals ${data.metrics.refusals?.values.count ?? 0}`);
    for (const [name, metric] of Object.entries(data.metrics)) {
        for (const [limit, result] of Object.entries(metric.thresholds ?? {})) {
            lines.push(`${result.ok ? "ok    " : "FAILED"} ${name} ${limit}`);
        }
    }
    return { stdout: lines.join("\n") + "\n" };
}
