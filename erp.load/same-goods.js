// Many sellers want the same few products at once, more than there are. Every order is soon cancelled and its goods
// come back, so selling, refusing and returning go on together all the time. Every order names its products in
// another sequence, which must not end in a deadlock.
import { Counter } from "k6/metrics";
import {
    DURATION, TREND_STATS, WARM_UP,
    customersOf, pick, productsOf, signInPeople, startTheClock, summary, think, uuid, write,
} from "./api.js";

const sold = new Counter("sold");
const PEOPLE = Number(__ENV.PEOPLE || 100);
const PAUSE = Number(__ENV.PAUSE || 0.2);
const PRODUCTS = 5;
/** Too few for everybody: 100 people hold about 90 pieces of each product at a time. */
const FEW = ({ stock }) => stock >= 50 && stock <= 80;

export const options = {
    setupTimeout: "2m",
    summaryTrendStats: TREND_STATS,
    scenarios: {
        rush: {
            executor: "constant-vus",
            vus: PEOPLE,
            duration: `${WARM_UP + DURATION}s`,
            gracefulStop: "5s",
        },
    },
    thresholds: {
        // Not enough goods is not an error. Anything else would be, also a stale version, because everybody changes
        // only their own orders.
        errors: ["rate==0"],
        "refusals{code:general.stale_version}": ["count==0"],
        // Both have to happen, or nothing was measured.
        sold: ["count>1000"],
        "refusals{code:stock.not_enough}": ["count>1000"],
    },
};

export function setup() {
    const people = signInPeople(PEOPLE, ["sales"]);
    const products = productsOf(people[0])
        .filter(FEW)
        .sort(() => Math.random() - 0.5)
        .slice(0, PRODUCTS)
        .map(({ id }) => id);
    return { people, products, customers: customersOf(people[0]), clock: startTheClock({ rush: DURATION }) };
}

export default function ({ people, products, customers, clock }) {
    const person = people[__VU - 1];
    const lines = [...products]
        .sort(() => Math.random() - 0.5)
        .slice(0, 3)
        .map((productId) => ({ productId, quantity: 1 + Math.floor(Math.random() * 5), discount: "" }));
    const body = { customerId: pick(customers), currency: "PLN", pickup: true, deliveryAddress: null, lines };
    const order = write(person, clock, "/api/orders", body, { key: uuid() });
    think(PAUSE);
    if (order) {
        sold.add(1);
        const { id, version } = order.json();
        write(person, clock, `/api/orders/${id}/cancel`, { version }, { name: "/api/orders/{id}/cancel" });
        think(PAUSE);
    }
}

export const handleSummary = (data) => summary(data);
