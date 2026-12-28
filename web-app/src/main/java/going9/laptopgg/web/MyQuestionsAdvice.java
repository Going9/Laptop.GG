package going9.laptopgg.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice(assignableTypes = {HomePageController.class, QuestionPageController.class})
public class MyQuestionsAdvice {
    private final MyQuestions mine;
    public MyQuestionsAdvice(MyQuestions mine) { this.mine = mine; }

    @ModelAttribute
    public void recent(HttpServletRequest request, HttpServletResponse response, Model model) {
        mine.show(request, response, model);
    }
}
