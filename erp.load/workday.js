// An ordinary day of a company: people of every role read, search, sell and invoice.
import {
    DURATION, TREND_STATS, WARM_UP, WORKDAY_LIMITS,
    customersOf, productsOf, signInPeople, startTheClock, summary,
} from "./api.js";
import { work } from "./days.js";

const PEOPLE = Number(__ENV.PEOPLE || 100);

export const options = {
    setupTimeout: "2m",
    summaryTrendStats: TREND_STATS,
    scenarios: {
        workday: {
            executor: "constant-vus",
            vus: PEOPLE,
            duration: `${WARM_UP + DURATION}s`,
            gracefulStop: "5s",
        },
    },
    thresholds: {
        read: [WORKDAY_LIMITS.read],
        write: [WORKDAY_LIMITS.write],
        report: [WORKDAY_LIMITS.report],
        errors: ["rate<0.001"],
        // Without a single answer the limits above would pass too.
        answers: ["count>0"],
    },
};

export function setup() {
    const people = signInPeople(PEOPLE);
    const seller = people.find(({ role }) => role === "sales");
    const products = productsOf(seller).map(({ id }) => id);
    return { people, products, customers: customersOf(seller), clock: startTheClock({ day: DURATION }) };
}

export default function (data) {
    work(data.people[__VU - 1], data);
}

export const handleSummary = (data) => summary(data);
