package going9.laptopgg.recommendation;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.util.Locale;

final class Numbers {
    private Numbers() {
    }

    static String compact(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    static String won(long value) {
        long abs = Math.abs(value);
        if (abs % 10_000 == 0) {
            return (value / 10_000) + "만원";
        }
        return new DecimalFormat("#,###", new java.text.DecimalFormatSymbols(Locale.KOREA)).format(value) + "원";
    }
}
