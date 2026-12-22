// Far more requests than the system can answer join an ordinary day, and then they go away. Those that do not fit
// have to be refused quickly, and afterwards everything has to work as before, without a restart.
import {
    DURATION, TREND_STATS, WARM_UP, WORKDAY_LIMITS,
    customersOf, pick, productsOf, read, shownIn, signInPeople, startTheClock, summary,
} from "./api.js";
import { work } from "./days.js";

const PEOPLE = Number(__ENV.PEOPLE || 100);
/** New requests every second, whether or not the previous ones have been answered. */
const CROWD = Number(__ENV.CROWD || 1000);

const PHASES = {
    before: DURATION * 0.25,
    crowd: DURATION * 0.3,
    // The last ones of the crowd still wait here for their answers.
    leaving: DURATION * 0.1,
    after: DURATION * 0.35,
};
const seconds = (number) => `${Math.round(number * 1000)}ms`;

export const options = {
    setupTimeout: "2m",
    summaryTrendStats: TREND_STATS,
    scenarios: {
        workday: {
            executor: "constant-vus",
            vus: PEOPLE,
            duration: seconds(WARM_UP + DURATION),
            gracefulStop: "5s",
        },
        crowd: {
            executor: "constant-arrival-rate",
            exec: "crowd",
            startTime: seconds(WARM_UP + PHASES.before),
            duration: seconds(PHASES.crowd),
            rate: CROWD,
            // Each waits for a few seconds at most.
            preAllocatedVUs: CROWD * 4,
            maxVUs: CROWD * 5,
            gracefulStop: "10s",
        },
    },
    thresholds: {
        ...shownIn(Object.keys(PHASES)),
        "errors{phase:before}": ["rate<0.001"],
        "errors{phase:after}": ["rate<0.001"],
        "read{phase:after}": [WORKDAY_LIMITS.read],
        "write{phase:after}": [WORKDAY_LIMITS.write],
        "report{phase:after}": [WORKDAY_LIMITS.report],
        // A request waits 3 s for a connection. The rest is the time to say so.
        "unavailable{phase:crowd}": ["p(95)<3500"],
        // In the crowd 503 is the only right refusal.
        "broken{phase:crowd}": ["count==0"],
        // Or it was not a crowd at all.
        "refusals{code:503}": ["count>0"],
    },
};

const LISTS = {
    sales: ["/api/orders", "/api/customers", "/api/products", "/api/dashboard"],
    warehouse: ["/api/products", "/api/products?lowStock=true", "/api/dashboard"],
    purchasing: ["/api/purchases", "/api/suppliers", "/api/products", "/api/dashboard"],
    finance: ["/api/invoices", "/api/invoices?overdue=true", "/api/customers", "/api/dashboard"],
};

export function setup() {
    const people = signInPeople(PEOPLE);
    const seller = people.find(({ role }) => role === "sales");
    // Everybody in the crowd keeps a copy, so only a few.
    const products = productsOf(seller).slice(0, 100).map(({ id }) => id);
    const customers = customersOf(seller).slice(0, 100);
    return { people, products, customers, clock: startTheClock(PHASES) };
}

export default function (data) {
    work(data.people[(__VU - 1) % data.people.length], data);
}

export function crowd({ people, clock }) {
    const person = pick(people);
    read(person, clock, pick(LISTS[person.role]));
}

export const handleSummary = (data) => summary(data, Object.keys(PHASES));
