package going9.laptopgg.web;

import going9.laptopgg.comment.CommentService;
import going9.laptopgg.web.dto.request.CommentDeleteRequest;
import going9.laptopgg.web.dto.request.CommentRequest;
import going9.laptopgg.web.dto.request.CommentUpdateRequest;
import going9.laptopgg.web.dto.response.CommentResponse;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/comments")
public class CommentController {
    private final CommentService comments;

    public CommentController(CommentService comments) {
        this.comments = comments;
    }

    @PostMapping
    public void saveComment(@RequestBody CommentRequest request) {
        comments.add(positiveOrZero(request.getLaptopId()), request.getAuthor(), request.getContent(),
                request.getPassWord());
    }

    @GetMapping
    public List<CommentResponse> getAllComments(@RequestParam Long laptopId) {
        return comments.listByLaptop(laptopId).stream().map(CommentResponse::from).toList();
    }

    @PutMapping("/{commentId}/edit")
    public void updateComment(@PathVariable Long commentId, @RequestBody CommentUpdateRequest request) {
        comments.update(commentId, request.getPassWord(), request.getContent());
    }

    @DeleteMapping("/{commentId}")
    public void deleteComment(@PathVariable Long commentId, @RequestBody CommentDeleteRequest request) {
        comments.delete(commentId, request.getPassWord());
    }

    private static long positiveOrZero(Long value) {
        return value == null ? 0L : value;
    }
}
