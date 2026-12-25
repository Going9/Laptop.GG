package going9.laptopgg.web.dto.response;

import java.util.List;

public record PagedResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean hasNext,
        boolean hasPrevious,
        List<SortOrderResponse> sort
) {
    public static <T> PagedResponse<T> of(List<T> all, int page, int size, List<SortOrderResponse> sort) {
        long total = all.size();
        int totalPages = size <= 0 ? 0 : (int) Math.ceil(total / (double) size);
        long offset = (long) Math.max(page, 0) * Math.max(size, 0);
        int from = (int) Math.min(offset, total);
        int to = (int) Math.min(offset + Math.max(size, 0), total);
        List<T> content = all.subList(from, to);
        return new PagedResponse<>(
                List.copyOf(content),
                page,
                size,
                total,
                totalPages,
                (long) page + 1L < totalPages,
                page > 0 && totalPages > 0,
                sort == null ? List.of() : List.copyOf(sort));
    }

    public record SortOrderResponse(String property, String direction) {
    }
}
