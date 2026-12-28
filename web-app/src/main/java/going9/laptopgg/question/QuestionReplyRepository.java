package going9.laptopgg.question;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface QuestionReplyRepository extends JpaRepository<QuestionReply, Long> {
    List<QuestionReply> findAllByQuestionIdOrderByIdAsc(long questionId);
    java.util.Optional<QuestionReply> findByIdAndQuestionId(long id, long questionId);
}

