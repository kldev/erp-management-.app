// An ordinary day of a company: people of every role read, search, sell and invoice, and think in between.
import {
    DURATION, TREND_STATS, WARM_UP,
    collect, page, pick, read, report, signInPeople, startTheClock, summary, think, uuid, write,
} from "./api.js";

const PEOPLE = Number(__ENV.PEOPLE || 100);
const PAUSE = Number(__ENV.PAUSE || 2);
const SEARCHES = ["biurko", "krzes", "lampa", "P-0012", "biały"];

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
        read: ["p(95)<500"],
        write: ["p(95)<800"],
        report: ["p(95)<1500"],
        errors: ["rate<0.001"],
        // Without a single answer the limits above would pass too.
        answers: ["count>0"],
    },
};

export function setup() {
    const people = signInPeople(PEOPLE);
    const seller = people.find(({ role }) => role === "sales");
    const products = collect(seller, "/api/products?active=true", 10)
        // Enough for a few measurements in a row.
        .filter(({ stock }) => stock >= 50)
        .map(({ id }) => id);
    const customers = collect(seller, "/api/customers?active=true", 5).map(({ id }) => id);
    return { people, products, customers, clock: startTheClock() };
}

export default function (data) {
    const person = data.people[__VU - 1];
    if (__ITER === 0) {
        // People do not all come to work in the same second.
        think(PAUSE);
    }
    DAYS[person.role](person, data);
}

const DAYS = {
    sales(person, { clock, products, customers }) {
        home(person, clock);
        read(person, clock, "/api/orders");
        think(PAUSE);
        if (Math.random() < 0.6) {
            read(person, clock, `/api/products?search=${encodeURIComponent(pick(SEARCHES))}`, "/api/products?search");
            think(PAUSE);
            sell(person, clock, products, customers);
        } else {
            openOne(person, clock, "/api/orders", `?page=${Math.floor(Math.random() * 20)}`);
        }
        think(PAUSE);
    },

    warehouse(person, { clock }) {
        home(person, clock);
        read(person, clock, "/api/products?lowStock=true");
        think(PAUSE);
        const product = openOne(person, clock, "/api/products", `?page=${Math.floor(Math.random() * 50)}`);
        if (product) {
            read(person, clock, `/api/stock/${product}/movements`, "/api/stock/{id}/movements");
        }
        think(PAUSE);
    },

    purchasing(person, { clock }) {
        home(person, clock);
        openOne(person, clock, "/api/purchases", "");
        think(PAUSE);
        read(person, clock, "/api/suppliers");
        think(PAUSE);
        read(person, clock, "/api/products?lowStock=true");
        think(PAUSE);
    },

    finance(person, { clock }) {
        home(person, clock);
        read(person, clock, "/api/invoices?overdue=true");
        think(PAUSE);
        if (Math.random() < 0.6) {
            invoice(person, clock);
        } else {
            const today = day(0);
            report(person, clock, "/api/reports/receivables");
            think(PAUSE);
            report(person, clock, `/api/reports/sales?from=${today.slice(0, 7)}-01&to=${today}`);
            think(PAUSE);
            report(person, clock, "/api/reports/stock-value");
        }
        think(PAUSE);
    },
};

/** One visit in ten goes through the front end, to see that it keeps up. */
function home(person, clock) {
    if (Math.random() < 0.1) {
        page(person, clock, "/");
    } else {
        read(person, clock, "/api/dashboard");
    }
    think(PAUSE);
}

function openOne(person, clock, path, query) {
    const items = read(person, clock, path + query, path)?.json("items") ?? [];
    think(PAUSE);
    if (items.length === 0) {
        return null;
    }
    const { id } = pick(items);
    read(person, clock, `${path}/${id}`, `${path}/{id}`);
    return id;
}

function sell(person, clock, products, customers) {
    const chosen = new Set([pick(products), pick(products), pick(products)]);
    const body = {
        customerId: pick(customers),
        currency: Math.random() < 0.1 ? "EUR" : "PLN",
        pickup: true,
        deliveryAddress: null,
        lines: [...chosen].map((productId) => ({
            productId,
            quantity: 1 + Math.floor(Math.random() * 3),
            discount: "",
        })),
    };
    const order = write(person, clock, "/api/orders", body, { key: uuid() });
    if (order && Math.random() < 0.7) {
        think(PAUSE);
        const { id, version } = order.json();
        write(person, clock, `/api/orders/${id}/ship`, { version }, { name: "/api/orders/{id}/ship" });
    }
}

function invoice(person, clock) {
    // Far enough apart, so that two people seldom choose the same order.
    const query = `/api/orders?invoiced=false&size=100&page=${Math.floor(Math.random() * 40)}`;
    const orders = (read(person, clock, query, "/api/orders?invoiced")?.json("items") ?? [])
        .filter(({ status }) => status !== "cancelled");
    think(PAUSE);
    if (orders.length === 0) {
        return;
    }
    const draft = write(person, clock, "/api/invoices/from-order", { orderId: pick(orders).id, dueDate: day(14) });
    if (draft) {
        const { id, version } = draft.json();
        waitForVatNumber(person, clock, id);
        write(person, clock, `/api/invoices/${id}/send`, { version }, { name: "/api/invoices/{id}/send" });
    }
}

/** Looks at the draft, as its page does. The number of a company abroad is checked within some seconds. */
function waitForVatNumber(person, clock, id) {
    for (let look = 0; look < 10; look++) {
        const draft = read(person, clock, `/api/invoices/${id}`, "/api/invoices/{id}");
        think(PAUSE);
        if (draft?.json("vatNumberCheck.status") !== "not_checked") {
            return;
        }
    }
}

function day(later) {
    return new Date(Date.now() + later * 24 * 60 * 60 * 1000).toISOString().slice(0, 10);
}

export const handleSummary = summary;
