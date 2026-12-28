package going9.laptopgg.question;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface QuestionReplyRepository extends JpaRepository<QuestionReply, Long> {
    List<QuestionReply> findAllByQuestionIdOrderByIdAsc(long questionId);

    Optional<QuestionReply> findByIdAndQuestionId(long id, long questionId);
}
