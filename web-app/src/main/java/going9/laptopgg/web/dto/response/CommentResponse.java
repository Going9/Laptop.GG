package going9.laptopgg.web.dto.response;

import going9.laptopgg.comment.CommentModels;

public record CommentResponse(Long id, String author, String content) {
    public static CommentResponse from(CommentModels.CommentResult result) {
        return new CommentResponse(result.id(), result.author(), result.content());
    }
}
