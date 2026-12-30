import React from "react";
import {
  AreaChart,
  Area,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  ResponsiveContainer,
  ReferenceLine,
} from "recharts";
import { chartData } from "./metrics";

const dateLabel = (d) =>
  new Date(d + "T00:00:00Z").toLocaleDateString("en-US", {
    month: "short",
    day: "numeric",
    timeZone: "UTC",
  });

export default function Demand({ data, demand }) {
  const points = chartData(data, demand);
  return (
    <section className="panel chart">
      <div className="sectionTitle">
        <h2>Sales &amp; demand</h2>
        <div className="legend">
          <span>Sold</span>
          <span>Forecast</span>
        </div>
      </div>
      <p>
        Units per day · 28 days of sales and a {data.horizon}-day projection
      </p>
      <div className="plot">
        <ResponsiveContainer width="100%" height="100%">
          <AreaChart
            data={points}
            margin={{ top: 14, right: 20, bottom: 0, left: -15 }}
          >
            <defs>
              <linearGradient id="fill" x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stopColor="#12a67d" stopOpacity=".24" />
                <stop offset="100%" stopColor="#12a67d" stopOpacity=".015" />
              </linearGradient>
            </defs>
            <CartesianGrid
              vertical={false}
              strokeDasharray="4 4"
              stroke="#e2e8e6"
            />
            <XAxis
              dataKey="date"
              tickFormatter={dateLabel}
              axisLine={false}
              tickLine={false}
              tickMargin={10}
              minTickGap={28}
              tick={{ fontSize: 11, fill: "#727c83" }}
            />
            <YAxis
              axisLine={false}
              tickLine={false}
              tick={{ fontSize: 11, fill: "#727c83" }}
              allowDecimals={false}
            />
            <Tooltip
              labelFormatter={dateLabel}
              contentStyle={{ borderRadius: 10, border: "1px solid #e4e9e7" }}
            />
            <ReferenceLine
              x={data.today}
              stroke="#9da9bc"
              strokeDasharray="4 4"
            />
            <Area
              name="Sold"
              dataKey="sales"
              type="monotone"
              stroke="#078865"
              strokeWidth={2.5}
              fill="url(#fill)"
              isAnimationActive={false}
            />
            <Area
              name="Forecast"
              dataKey="forecast"
              type="linear"
              stroke="#7762d9"
              strokeWidth={2.5}
              strokeDasharray="6 4"
              fill="#7762d9"
              fillOpacity={0.08}
              isAnimationActive={false}
            />
          </AreaChart>
        </ResponsiveContainer>
      </div>
    </section>
  );
}
