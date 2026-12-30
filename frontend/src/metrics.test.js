import test from "node:test";
import assert from "node:assert/strict";
import { summary, chartData } from "./metrics.js";
test("only shortages enter the queue, largest first", () => {
  const rows = [5, 0, 15].map((reorder) => ({
    stock: 10,
    forecast: { demand: 10, reorder },
  }));
  assert.deepEqual(summary(rows), {
    stock: 30,
    demand: 30,
    orders: [rows[2], rows[0]],
  });
});
test("forecast starts today and crosses the UTC year boundary", () => {
  const days = chartData(
    {
      today: "2026-12-31",
      horizon: 7,
      history: [{ date: "2026-12-30", units: 1 }],
    },
    21,
  );
  assert.equal(days.length, 8);
  assert.deepEqual(days.at(-1), { date: "2027-01-06", forecast: 3 });
});
