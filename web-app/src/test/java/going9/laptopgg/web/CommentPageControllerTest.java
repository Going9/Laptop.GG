package going9.laptopgg.web;

import going9.laptopgg.comment.CommentModels;
import going9.laptopgg.comment.CommentService;
import going9.laptopgg.web.dto.request.CommentRequest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CommentPageControllerTest {
    private final CommentService comments = mock(CommentService.class);
    private final CommentPageController controller = new CommentPageController(comments);

    @Test
    void commentCreateRedirectsToLaptopDetailAfterServiceCall() {
        CommentRequest request = new CommentRequest();
        request.setLaptopId(3L);
        request.setAuthor("iggy");
        request.setContent("좋아요");
        request.setPassWord("pw");

        String viewName = controller.addComment(request);

        assertThat(viewName).isEqualTo("redirect:/laptops/3");
        verify(comments).add(3L, "iggy", "좋아요", "pw");
    }

    @Test
    void commentEditRedirectsToCanonicalLaptopDetailAfterServiceCall() {
        CommentRequest request = new CommentRequest();
        request.setLaptopId(999L);
        request.setContent("수정");
        request.setPassWord("pw");
        when(comments.update(7L, "pw", "수정")).thenReturn(new CommentModels.CommentMutationResult(3L));

        String viewName = controller.editComment(7L, request);

        assertThat(viewName).isEqualTo("redirect:/laptops/3");
        verify(comments).update(7L, "pw", "수정");
    }

    @Test
    void commentDeleteRedirectsToCanonicalLaptopDetailAfterServiceCall() {
        CommentRequest request = new CommentRequest();
        request.setLaptopId(999L);
        request.setPassWord("pw");
        when(comments.delete(7L, "pw")).thenReturn(new CommentModels.CommentMutationResult(3L));

        String viewName = controller.deleteComment(7L, request);

        assertThat(viewName).isEqualTo("redirect:/laptops/3");
        verify(comments).delete(7L, "pw");
    }
}
