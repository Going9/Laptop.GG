package going9.laptopgg.pricing;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class PriceTrend {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final List<PriceStep> steps;
    private final String line;
    private final String endDot;
    private final String lastDate;

    public PriceTrend(List<PriceStep> steps, String line, String endDot, String lastDate) {
        this.steps = List.copyOf(steps);
        this.line = line;
        this.endDot = endDot;
        this.lastDate = lastDate;
    }

    public List<PriceStep> getSteps() {
        return steps;
    }

    public String getLine() {
        return line;
    }

    public String getEndDot() {
        return endDot;
    }

    public String getLastDate() {
        return lastDate;
    }

    public PriceStep getFirst() {
        return steps.get(0);
    }

    public PriceStep getCurrent() {
        return steps.get(steps.size() - 1);
    }

    public int getLowest() {
        return steps.stream().mapToInt(PriceStep::price).min().orElseThrow();
    }

    public int getHighest() {
        return steps.stream().mapToInt(PriceStep::price).max().orElseThrow();
    }

    /** history is oldest first. A price holds until the next record, so the line is stepped, not sloped. */
    public static PriceTrend of(List<PriceRecord> history, Instant checkedAt) {
        List<PriceRecord> records = new ArrayList<>();
        for (int i = 0; i < history.size(); i++) {
            PriceRecord record = history.get(i);
            if (i == 0 || record.price() != history.get(i - 1).price()) {
                records.add(record);
            }
        }
        if (records.isEmpty()) {
            return null;
        }
        Instant start = records.get(0).capturedAt();
        Instant end = records.get(records.size() - 1).capturedAt();
        if (checkedAt != null && checkedAt.isAfter(end)) {
            end = checkedAt;
        }
        double span = Math.max(end.toEpochMilli() - start.toEpochMilli(), 1L);
        int low = records.stream().mapToInt(PriceRecord::price).min().orElseThrow();
        int high = records.stream().mapToInt(PriceRecord::price).max().orElseThrow();
        double range = Math.max(high - low, 1);

        List<PriceStep> steps = new ArrayList<>();
        for (int i = 0; i < records.size(); i++) {
            PriceRecord record = records.get(i);
            Instant until = i + 1 < records.size() ? records.get(i + 1).capturedAt() : end;
            Integer change = i > 0 ? record.price() - records.get(i - 1).price() : null;
            steps.add(new PriceStep(
                    day(record.capturedAt()),
                    record.price(),
                    change,
                    number(x(record.capturedAt(), start, span)),
                    number(x(until, start, span) - x(record.capturedAt(), start, span))));
        }
        StringBuilder line = new StringBuilder("M0 ").append(y(records.get(0).price(), low, range));
        for (PriceStep step : steps) {
            line.append("H").append(step.x()).append("V").append(y(step.price(), low, range));
        }
        line.append("H100");
        return new PriceTrend(
                steps,
                line.toString(),
                "M100 " + y(records.get(records.size() - 1).price(), low, range) + "h0",
                day(end));
    }

    private static double x(Instant at, Instant start, double span) {
        return (at.toEpochMilli() - start.toEpochMilli()) / span * 100.0;
    }

    private static String y(int price, int low, double range) {
        return number(100.0 - (price - low) / range * 100.0);
    }

    private static String day(Instant instant) {
        return instant.atZone(SEOUL).toLocalDate().toString();
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
