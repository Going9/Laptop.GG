package going9.laptopgg.comment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "comment")
public class Comment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "laptop_id", nullable = false)
    private Long laptopId;

    @Column(nullable = false)
    private String author;

    @Column(nullable = false)
    private String content;

    @Column(name = "pass_word", nullable = false)
    private String passWord;

    protected Comment() {
    }

    public Comment(Long laptopId, String author, String content, String passWord) {
        this.laptopId = laptopId;
        this.author = author;
        this.content = content;
        this.passWord = passWord;
    }

    public Long getId() {
        return id;
    }

    public Long getLaptopId() {
        return laptopId;
    }

    public String getAuthor() {
        return author;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getPassWord() {
        return passWord;
    }
}
