package going9.laptopgg.question;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "question")
public class Question {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String title;

    @Column(nullable = false, length = 2000)
    private String content;

    @Column(name = "pass_word", nullable = false)
    private String passWord;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Question() {
    }

    public Question(String title, String content, String passWord, Instant createdAt) {
        this.title = title;
        this.content = content;
        this.passWord = passWord;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getContent() {
        return content;
    }

    public String getPassWord() {
        return passWord;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
