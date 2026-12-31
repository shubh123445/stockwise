package dev.stockpilot;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ForecastTest {
    @Test
    void accountsForZeroSalesDaysAndRoundsOnce() {
        var f = Forecast.calculate(28, 17, 3, 2, 7);
        assertEquals(5, f.demand());
        assertEquals(4, f.reorder());
    }

    @Test
    void avoidsNegativeOrders() {
        var f = Forecast.calculate(28, 28, 35, 5, 30);
        assertEquals(30, f.demand());
        assertEquals(0, f.reorder());
    }

    @Test
    void usesOnlyBufferForNewItems() {
        var f = Forecast.calculate(0, 0, 2, 5, 7);
        assertEquals(0, f.demand());
        assertEquals(3, f.reorder());
    }

    @Test
    void handlesPartialHistory() {
        assertEquals(15, Forecast.calculate(2, 1, 0, 0, 30).demand());
    }
}
