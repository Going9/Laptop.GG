package going9.laptopgg.pricing;

import java.time.Instant;

public record PriceRecord(int price, Instant capturedAt) {
    public int getPrice() {
        return price;
    }

    public Instant getCapturedAt() {
        return capturedAt;
    }
}
