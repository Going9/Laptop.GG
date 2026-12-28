package going9.laptopgg.question;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import java.time.Instant;

@Entity
@Table(name = "question_reply", indexes = @Index(name = "question_reply_question_id_idx", columnList = "question_id"))
public class QuestionReply {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Question question;
    @Column(nullable = false)
    private boolean curator;
    @Column(nullable = false, length = 2000)
    private String content;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    protected QuestionReply() {}
    public QuestionReply(Question question, boolean curator, String content, Instant createdAt) {
        this.question = question; this.curator = curator; this.content = content; this.createdAt = createdAt;
    }
    public Long getId() { return id; }
    public boolean isCurator() { return curator; }
    public String getContent() { return content; }
    public Instant getCreatedAt() { return createdAt; }
}

