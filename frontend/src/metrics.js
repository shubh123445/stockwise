export function summary(products) {
  const sum = (select) => products.reduce((total, p) => total + select(p), 0);
  return {
    stock: sum((p) => p.stock),
    demand: sum((p) => p.forecast.demand),
    orders: products
      .filter((p) => p.forecast.reorder > 0)
      .sort((a, b) => b.forecast.reorder - a.forecast.reorder),
  };
}

export function chartData({ history, today, horizon }, demand) {
  const points = history.map((d) => ({ date: d.date, sales: d.units }));
  const daily = Math.round((demand / horizon) * 10) / 10;
  for (let i = 0; i < horizon; i++) {
    const day = new Date(today + "T00:00:00Z");
    day.setUTCDate(day.getUTCDate() + i);
    points.push({ date: day.toISOString().slice(0, 10), forecast: daily });
  }
  return points;
}
