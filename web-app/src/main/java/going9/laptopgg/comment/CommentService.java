package going9.laptopgg.comment;

import going9.laptopgg.catalog.AuthenticationFailedException;
import going9.laptopgg.catalog.InvalidCommandException;
import going9.laptopgg.catalog.LaptopRepository;
import going9.laptopgg.catalog.ResourceNotFoundException;
import going9.laptopgg.config.PasswordHasher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
public class CommentService {
    private final CommentRepository comments;
    private final LaptopRepository laptops;
    private final PasswordHasher passwordHasher;
    private final boolean affiliateOnly;

    public CommentService(CommentRepository comments, LaptopRepository laptops, PasswordHasher passwordHasher,
                          @Value("${LAPTOPGG_AFFILIATE_ONLY:true}") boolean affiliateOnly) {
        this.comments = comments;
        this.laptops = laptops;
        this.passwordHasher = passwordHasher;
        this.affiliateOnly = affiliateOnly;
    }

    @Transactional
    public void add(long laptopId, String author, String content, String password) {
        requirePositiveId("laptopId", laptopId);
        requireText("author", author, 40);
        requireText("content", content, 255);
        requirePassword(password);
        requireLaptop(laptopId);
        String normalizedAuthor = author.trim();
        String normalizedContent = content.trim();
        String hash = passwordHasher.hash(password);
        comments.save(new Comment(laptopId, normalizedAuthor, normalizedContent, hash));
    }

    @Transactional(readOnly = true)
    public List<CommentModels.CommentResult> listByLaptop(long laptopId) {
        requirePositiveId("laptopId", laptopId);
        requireLaptop(laptopId);
        return comments.findAllByLaptopIdOrderByIdAsc(laptopId).stream()
                .map(comment -> new CommentModels.CommentResult(
                        comment.getId(), comment.getAuthor(), comment.getContent()))
                .toList();
    }

    public CommentModels.CommentMutationResult update(long commentId, String password, String content) {
        requirePositiveId("commentId", commentId);
        requireText("content", content, 255);
        requirePassword(password);
        String normalizedContent = content.trim();
        // Password verification runs outside a transaction; each repository call owns its short transaction.
        Comment comment = authorized(commentId, password);
        comment.setContent(normalizedContent);
        comments.save(comment);
        return new CommentModels.CommentMutationResult(comment.getLaptopId());
    }

    public CommentModels.CommentMutationResult delete(long commentId, String password) {
        requirePositiveId("commentId", commentId);
        requirePassword(password);
        Comment comment = authorized(commentId, password);
        Long laptopId = comment.getLaptopId();
        comments.delete(comment);
        return new CommentModels.CommentMutationResult(laptopId);
    }

    private Comment authorized(long commentId, String password) {
        Comment comment = comments.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment", commentId));
        if (!passwordHasher.matches(password, comment.getPassWord())) {
            throw new AuthenticationFailedException("비밀번호가 일치하지 않습니다.");
        }
        return comment;
    }

    private void requireLaptop(long laptopId) {
        boolean exists = affiliateOnly
                ? laptops.existsByIdAndAffiliateActiveTrueAndAffiliateUrlIsNotNull(laptopId)
                : laptops.existsById(laptopId);
        if (!exists) {
            throw new ResourceNotFoundException("Laptop", laptopId);
        }
    }

    private static void requirePositiveId(String fieldName, long value) {
        if (value <= 0) {
            throw new InvalidCommandException(fieldName + " must be positive.");
        }
    }

    private static void requireText(String fieldName, String value, int maxLength) {
        requireNonBlank(fieldName, value);
        if (value.length() > maxLength) {
            throw new InvalidCommandException(fieldName + " must be at most " + maxLength + " characters.");
        }
    }

    private static void requirePassword(String value) {
        requireNonBlank("password", value);
        if (value.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidCommandException("password must be at most 72 UTF-8 bytes.");
        }
    }

    private static void requireNonBlank(String fieldName, String value) {
        if (value == null || value.isBlank() || value.indexOf('\u0000') >= 0) {
            throw new InvalidCommandException(fieldName + " must not be blank.");
        }
    }
}
