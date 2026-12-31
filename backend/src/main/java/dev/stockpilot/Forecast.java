package dev.stockpilot;

record Forecast(int historyDays, long sold, long demand, long reorder, String status) {
    static Forecast calculate(int days, long sold, int stock, int safety, int horizon) {
        // Round the final horizon once, using total units / calendar days.
        long demand = days == 0 ? 0 : Math.ceilDiv(sold * horizon, days);
        long reorder = Math.max(0, demand + safety - stock);
        String status =
                stock == 0
                        ? "Out of stock"
                        : stock < safety
                                ? "Low stock"
                                : reorder > 0 ? "Reorder" : days == 0 ? "New" : "Healthy";
        return new Forecast(days, sold, demand, reorder, status);
    }
}
