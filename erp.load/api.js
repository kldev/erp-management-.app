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
/** How long it took to say that there is no room. */
const unavailable = new Trend("unavailable", true);
/** Not even a refusal: no answer, or an error of the program. */
const broken = new Counter("broken");
const answers = new Counter("answers");
const errors = new Rate("errors");
const refusals = new Counter("refusals");

// Somebody else was faster. The person would see a message, and nothing is broken.
const EXPECTED = ["stock.not_enough", "general.stale_version"];

export const WORKDAY_LIMITS = { read: "p(95)<500", write: "p(95)<800", report: "p(95)<1500" };

export const pick = (list) => list[Math.floor(Math.random() * list.length)];

/** From half to one and a half of the given time, so people do not work in step. */
export const think = (seconds) => sleep(seconds * (0.5 + Math.random()));

/**
 * Signs in all the people before the measurement, because checking a password is slow on purpose.
 * There are fewer accounts than people at once, so some accounts work on two computers.
 */
export function signInPeople(count, roles = ["sales", "warehouse", "purchasing", "finance"]) {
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
        const own = http.get(`${API}/api/auth/me`, asPerson({ session })).json("roles");
        const role = roles.find((one) => own.includes(one));
        if (role) {
            people.push({ session, role });
        }
    }
    return people;
}

/** Active products with enough pieces for a few measurements in a row. */
export function productsOf(person) {
    return collect(person, "/api/products?active=true", 10).filter(({ stock }) => stock >= 50);
}

export function customersOf(person) {
    return collect(person, "/api/customers?active=true", 5).map(({ id }) => id);
}

/** Items from many pages of a list, so that people do not all ask for the same ones. */
function collect(person, path, pages) {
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

/** The last step of a setup: phases that follow the warm-up, with their length in seconds. The script that runs k6 waits for this line. */
export function startTheClock(phases) {
    let from = Date.now() + WARM_UP * 1000;
    console.log("People are signed in");
    return Object.entries(phases).map(([phase, seconds]) => {
        const start = from;
        from += seconds * 1000;
        return { phase, from: start, until: from };
    });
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
    // The front end answers 500 with a "try again" page, when the API has had no time for it.
    const pageRefused = kind === "page" && answer.status === 500;
    const code = ok ? null : pageRefused ? "page 500" : codeOf(answer) || String(answer.status);
    const now = Date.now();
    const current = clock.find(({ from, until }) => now >= from && now < until);
    if (current) {
        const phase = { phase: current.phase };
        answers.add(1, phase);
        errors.add(!ok && !EXPECTED.includes(code), phase);
        if (ok) {
            times[kind].add(answer.timings.duration, phase);
        } else {
            refusals.add(1, { code });
        }
        if (answer.status === 503) {
            unavailable.add(answer.timings.duration, phase);
        } else if (!ok && !pageRefused && !EXPECTED.includes(code)) {
            broken.add(1, phase);
            console.warn(`${name}: ${code} ${answer.error}`);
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

/** The result as small tables, instead of the long one of k6. With phases it has one for each of them. */
export function summary(data, phases = [null]) {
    const lines = [];
    for (const phase of phases) {
        const metric = (name) => data.metrics[phase ? `${name}{phase:${phase}}` : name]?.values;
        const rows = [...Object.keys(times), "unavailable"]
            .map((name) => [name, metric(name)])
            .filter(([, values]) => values?.count);
        if (rows.length > 0) {
            lines.push("", (phase ?? "").padEnd(12) + "   answers     p50 ms     p95 ms     max ms");
        }
        for (const [name, values] of rows) {
            const numbers = [values.count, values.med, values["p(95)"], values.max];
            lines.push(name.padEnd(11) + numbers.map((n) => n.toFixed(0).padStart(11)).join(""));
        }
    }
    const { answers: all, errors: failed, refusals: refused } = data.metrics;
    lines.push("", `${((all?.values.count ?? 0) / DURATION).toFixed(1)} answers a second for ${DURATION} s`);
    lines.push(`errors   ${failed?.values.passes ?? 0} (${((failed?.values.rate ?? 0) * 100).toFixed(2)}%)`);
    lines.push(`refusals ${refused?.values.count ?? 0}`);
    for (const [name, { thresholds, values }] of Object.entries(data.metrics)) {
        for (const [limit, { ok }] of Object.entries(thresholds ?? {})) {
            if (limit !== SHOWN) {
                const count = values.count === undefined ? "" : ` (${values.count})`;
                lines.push(`${ok ? "ok    " : "FAILED"} ${name} ${limit}${count}`);
            }
        }
    }
    return { stdout: lines.join("\n") + "\n" };
}

// k6 counts a phase separately only when some limit asks about it, so this one is always kept.
const SHOWN = "max>=0";

export function shownIn(phases) {
    const names = [...Object.keys(times), "unavailable"];
    return Object.fromEntries(
        phases.flatMap((phase) => names.map((name) => [`${name}{phase:${phase}}`, [SHOWN]])),
    );
}
