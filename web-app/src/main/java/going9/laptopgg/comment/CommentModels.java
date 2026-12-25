package going9.laptopgg.comment;

public final class CommentModels {
    private CommentModels() {
    }

    public record CommentResult(Long id, String author, String content) {
    }

    public record CommentMutationResult(Long laptopId) {
    }
}
