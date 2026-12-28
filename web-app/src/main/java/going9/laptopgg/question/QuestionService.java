package going9.laptopgg.question;

import going9.laptopgg.catalog.AuthenticationFailedException;
import going9.laptopgg.catalog.InvalidCommandException;
import going9.laptopgg.catalog.ResourceNotFoundException;
import going9.laptopgg.config.PasswordHasher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class QuestionService {
    private final QuestionRepository questions;
    private final QuestionReplyRepository replies;
    private final PasswordHasher hasher;
    private final JdbcClient jdbc;
    private final Clock clock;

    public QuestionService(QuestionRepository questions, QuestionReplyRepository replies,
                           PasswordHasher hasher, JdbcClient jdbc, Clock clock) {
        this.questions = questions;
        this.replies = replies;
        this.hasher = hasher;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public record Summary(long id, String title, Instant createdAt, long replyCount, boolean answered) {
    }

    public record Listing(List<Summary> rows, int page, int pages) {
    }

    public Listing list(int requestedPage, boolean admin) {
        long count = questions.count();
        int pages = Math.max(1, (int) ((count + 19) / 20));
        int page = Math.max(1, Math.min(requestedPage, pages));
        String priority = admin ? """
                case when not exists (select 1 from question_reply latest
                    where latest.question_id = q.id and latest.curator = true
                    and latest.id = (select max(last_reply.id) from question_reply last_reply where last_reply.question_id = q.id))
                    then 0 else 1 end,
                """ : "";
        List<Summary> rows = jdbc.sql("""
                select q.id, q.title, q.created_at, count(r.id) as reply_count,
                    case when sum(case when r.curator = true then 1 else 0 end) > 0 then true else false end as answered
                from question q left join question_reply r on r.question_id = q.id
                group by q.id, q.title, q.created_at
                order by """ + " " + priority + " q.created_at desc, q.id desc limit 20 offset :offset")
                .param("offset", (page - 1) * 20)
                .query((rs, n) -> new Summary(rs.getLong("id"), rs.getString("title"),
                        rs.getTimestamp("created_at").toInstant(), rs.getLong("reply_count"), rs.getBoolean("answered")))
                .list();
        return new Listing(rows, page, pages);
    }

    public Question get(long id) {
        return questions.findById(id).orElseThrow(() -> new ResourceNotFoundException("Question", id));
    }

    public List<QuestionReply> replies(long id) {
        return replies.findAllByQuestionIdOrderByIdAsc(id);
    }

    // Repository calls own short transactions; expensive password work stays outside them.
    public long create(String title, String content, String password) {
        return create(title, content, password, null, null);
    }

    public long create(String title, String content, String password, String laptopIds, String resultQuery) {
        String normalizedTitle = text(title, "제목", 80);
        boolean attached = laptopIds != null || resultQuery != null;
        String normalizedContent = attached && (content == null || (content.isBlank() && content.length() <= 2000))
                ? "" : text(content, "본문", 2000);
        password(password);
        String hash = hasher.hash(password);
        Question question = new Question(normalizedTitle, normalizedContent, hash, clock.instant());
        question.attach(laptopIds, resultQuery);
        return questions.save(question).getId();
    }

    public List<Summary> recent(List<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        String marks = ids.stream().map(id -> "?").collect(Collectors.joining(","));
        Map<Long, Summary> found = new HashMap<>();
        jdbc.sql("""
                select q.id, q.title, q.created_at,
                    case when sum(case when r.curator = true then 1 else 0 end) > 0 then true else false end as answered
                from question q left join question_reply r on r.question_id = q.id
                where q.id in (%s)
                group by q.id, q.title, q.created_at
                """.formatted(marks))
                .params(ids)
                .query((rs, n) -> new Summary(rs.getLong("id"), rs.getString("title"),
                        rs.getTimestamp("created_at").toInstant(), 0, rs.getBoolean("answered")))
                .list()
                .forEach(row -> found.put(row.id(), row));
        return ids.stream().map(found::get).filter(Objects::nonNull).limit(2).toList();
    }

    public void reply(long id, String content, String password) {
        String normalizedContent = text(content, "답글", 2000);
        Question question = authorized(id, password);
        replies.save(new QuestionReply(question, false, normalizedContent, clock.instant()));
    }

    public void curatorReply(long id, String content) {
        String normalizedContent = text(content, "답글", 2000);
        replies.save(new QuestionReply(get(id), true, normalizedContent, clock.instant()));
    }

    public void delete(long id, String password) {
        questions.delete(authorized(id, password));
    }

    public void adminDelete(long id) {
        questions.delete(get(id));
    }

    public void deleteReply(long id, long replyId) {
        replies.delete(replies.findByIdAndQuestionId(replyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("QuestionReply", replyId)));
    }

    private Question authorized(long id, String password) {
        password(password);
        Question question = get(id);
        if (!hasher.matches(password, question.getPassWord())) {
            throw new AuthenticationFailedException("글 비밀번호가 맞지 않아요.");
        }
        return question;
    }

    private static String text(String value, String label, int max) {
        String normalized = value == null ? "" : value.replace("\r\n", "\n");
        if (normalized.isBlank() || normalized.indexOf('\u0000') >= 0) {
            throw new InvalidCommandException(label + "을 적어 주세요.");
        }
        if (normalized.length() > max) {
            throw new InvalidCommandException(label + "은 " + (max == 80 ? "80" : "2,000") + "자까지 적을 수 있어요.");
        }
        return normalized.trim();
    }

    private static void password(String value) {
        if (value == null || value.isBlank() || value.indexOf('\u0000') >= 0 || value.length() < 4) {
            throw new InvalidCommandException("비밀번호는 4자 이상으로 적어 주세요.");
        }
        if (value.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidCommandException("비밀번호가 너무 길어요.");
        }
    }
}
