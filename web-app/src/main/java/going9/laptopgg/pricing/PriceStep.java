package going9.laptopgg.pricing;

/** One price period. x/width are percentages of the chart; change is null for the first known price. */
public record PriceStep(String date, int price, Integer change, String x, String width) {
    public String getDate() {
        return date;
    }

    public int getPrice() {
        return price;
    }

    public Integer getChange() {
        return change;
    }

    public String getX() {
        return x;
    }

    public String getWidth() {
        return width;
    }
}
