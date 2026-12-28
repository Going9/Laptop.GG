package going9.laptopgg.web;

import going9.laptopgg.catalog.InvalidCommandException;
import going9.laptopgg.question.QuestionProducts;
import going9.laptopgg.question.QuestionService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;


@PageController
@RequestMapping("/admin/questions")
public class AdminQuestionPageController {
    private final QuestionService questions;
    private final QuestionContext context;
    private final QuestionProducts products;

    public AdminQuestionPageController(QuestionService questions, QuestionContext context, QuestionProducts products) {
        this.questions = questions;
        this.context = context;
        this.products = products;
    }

    @ModelAttribute
    public void navigation(Model model) {
        model.addAttribute("adminSection", "questions");
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "1") int page, Model model) {
        model.addAttribute("listing", questions.list(page, true));
        return "admin/questions";
    }

    @GetMapping("/{id}")
    public String thread(@PathVariable long id, Model model) {
        var question = questions.get(id);
        model.addAttribute("question", question);
        model.addAttribute("attachment", context.stored(question.getLaptopIds(), question.getResultQuery()));
        var replies = products.publicReplies(questions.replies(id));
        model.addAttribute("replies", replies);
        model.addAttribute("purchaseUrls", context.purchaseUrls(replies));
        return "admin/question-thread";
    }

    @PostMapping("/{id}/replies")
    public String reply(@PathVariable long id, @RequestParam(defaultValue = "") String content,
                        HttpServletResponse response, Model model) {
        try {
            questions.curatorReply(id, content);
            return "redirect:/admin/questions/" + id;
        } catch (InvalidCommandException ex) {
            response.setStatus(400);
            model.addAttribute("content", content);
            model.addAttribute("error", ex.getMessage());
            return thread(id, model);
        }
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable long id) {
        questions.adminDelete(id);
        return "redirect:/admin/questions";
    }

    @PostMapping("/{id}/replies/{replyId}/delete")
    public String deleteReply(@PathVariable long id, @PathVariable long replyId) {
        questions.deleteReply(id, replyId);
        return "redirect:/admin/questions/" + id;
    }
}
