package going9.laptopgg.web;

import going9.laptopgg.comment.CommentModels;
import going9.laptopgg.comment.CommentService;
import going9.laptopgg.web.dto.request.CommentRequest;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

@PageController
public class CommentPageController {
    private final CommentService comments;

    public CommentPageController(CommentService comments) {
        this.comments = comments;
    }

    @PostMapping("/comments")
    public String addComment(@ModelAttribute CommentRequest request) {
        long laptopId = request.getLaptopId() == null ? 0L : request.getLaptopId();
        comments.add(laptopId, request.getAuthor(), request.getContent(), request.getPassWord());
        return "redirect:/laptops/" + laptopId;
    }

    @PostMapping("/comments/{commentId}/edit")
    public String editComment(@PathVariable Long commentId, @ModelAttribute CommentRequest request) {
        CommentModels.CommentMutationResult result = comments.update(
                commentId, request.getPassWord(), request.getContent());
        return "redirect:/laptops/" + result.laptopId();
    }

    @PostMapping("/comments/{commentId}/delete")
    public String deleteComment(@PathVariable Long commentId, @ModelAttribute CommentRequest request) {
        CommentModels.CommentMutationResult result = comments.delete(commentId, request.getPassWord());
        return "redirect:/laptops/" + result.laptopId();
    }
}
