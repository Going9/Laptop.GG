package going9.laptopgg.comment;

import going9.laptopgg.config.PasswordHasher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {
        "LAPTOPGG_AFFILIATE_ONLY=false",
        "spring.datasource.url=jdbc:h2:mem:comment-tx-boundary;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE"
})
@ActiveProfiles("test")
class CommentTransactionBoundaryTest {
    @Autowired
    private CommentService comments;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoBean
    private PasswordHasher passwordHasher;

    private final AtomicBoolean transactionActiveDuringMatch = new AtomicBoolean(true);

    @BeforeEach
    void reset() {
        jdbc.update("delete from comment");
        jdbc.update("delete from laptop");
        jdbc.update("""
                insert into laptop (name, image_url, detail_page, price_checked_at, affiliate_active, offer_status)
                values ('댓글 경계 테스트', '/fixture.svg', '/fixture', current_timestamp, false, 'AVAILABLE')
                """);
        transactionActiveDuringMatch.set(true);
        when(passwordHasher.hash(anyString())).thenReturn("hashed-password");
        when(passwordHasher.matches(anyString(), anyString())).thenAnswer(invocation -> {
            transactionActiveDuringMatch.set(TransactionSynchronizationManager.isActualTransactionActive());
            return true;
        });
    }

    @Test
    void updateAndDeleteComparePasswordOutsideTransaction() {
        long laptopId = jdbc.queryForObject("select id from laptop", Long.class);
        comments.add(laptopId, "작성자", "원래 댓글", "password");
        long commentId = jdbc.queryForObject("select id from comment", Long.class);

        comments.update(commentId, "password", "수정된 댓글");
        assertThat(transactionActiveDuringMatch.get()).isFalse();
        assertThat(jdbc.queryForObject("select content from comment where id = ?", String.class, commentId))
                .isEqualTo("수정된 댓글");

        transactionActiveDuringMatch.set(true);
        comments.delete(commentId, "password");
        assertThat(transactionActiveDuringMatch.get()).isFalse();
        assertThat(jdbc.queryForObject("select count(*) from comment", Long.class)).isZero();
    }
}
