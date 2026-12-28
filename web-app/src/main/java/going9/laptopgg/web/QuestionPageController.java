package going9.laptopgg.web;

import going9.laptopgg.ai.AiCallLimiter;
import going9.laptopgg.catalog.AuthenticationFailedException;
import going9.laptopgg.catalog.InvalidCommandException;
import going9.laptopgg.question.Question;
import going9.laptopgg.question.QuestionProducts;
import going9.laptopgg.question.QuestionReply;
import going9.laptopgg.question.QuestionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.Clock;

@PageController
public class QuestionPageController {
    private final QuestionService questions;
    private final QuestionProducts products;
    private final AiCallLimiter limiter;

    public QuestionPageController(QuestionService questions, QuestionProducts products, Clock clock) {
        this.questions = questions;
        this.products = products;
        this.limiter = new AiCallLimiter(clock);
    }

    @GetMapping("/questions")
    public String list(@RequestParam(defaultValue = "1") int page, Model model) {
        model.addAttribute("listing", questions.list(page, false));
        model.addAttribute("seo", new CatalogSeo("직접 문의 | LaptopGG",
                "전문 큐레이터에게 직접 물어보세요", CatalogSeo.SITE_ORIGIN + "/questions"));
        return "questions";
    }

    @GetMapping("/questions/{id}")
    public String thread(@PathVariable long id, Model model) {
        Question question = questions.get(id);
        var replies = questions.replies(id);
        boolean answered = replies.stream().anyMatch(QuestionReply::isCurator);
        model.addAttribute("question", question);
        model.addAttribute("replies", products.publicReplies(replies));
        model.addAttribute("answered", answered);
        model.addAttribute("noindex", !answered);
        model.addAttribute("seo", new CatalogSeo(question.getTitle() + " | LaptopGG",
                question.getContent().substring(0, Math.min(175, question.getContent().length())),
                CatalogSeo.SITE_ORIGIN + "/questions/" + id));
        return "question-thread";
    }

    @PostMapping("/questions")
    public String create(@RequestParam(defaultValue = "") String title, @RequestParam(defaultValue = "") String content,
                         @RequestParam(defaultValue = "") String passWord, HttpServletRequest request,
                         HttpServletResponse response, Model model) {
        model.addAttribute("title", title);
        model.addAttribute("content", content);
        try {
            acquire(request);
            return "redirect:/questions/" + questions.create(title, content, passWord);
        } catch (InvalidCommandException | AuthenticationFailedException | LimitExceeded ex) {
            error(ex, response, model);
            return list(1, model);
        }
    }

    @PostMapping("/questions/{id}/replies")
    public String reply(@PathVariable long id, @RequestParam(defaultValue = "") String content,
                        @RequestParam(defaultValue = "") String passWord, HttpServletRequest request,
                        HttpServletResponse response, Model model) {
        model.addAttribute("content", content);
        try {
            acquire(request);
            questions.reply(id, content, passWord);
            return "redirect:/questions/" + id;
        } catch (InvalidCommandException | AuthenticationFailedException | LimitExceeded ex) {
            error(ex, response, model);
            return thread(id, model);
        }
    }

    @PostMapping("/questions/{id}/delete")
    public String delete(@PathVariable long id, @RequestParam(defaultValue = "") String passWord,
                         HttpServletRequest request, HttpServletResponse response, Model model) {
        try {
            acquire(request);
            questions.delete(id, passWord);
            return "redirect:/questions";
        } catch (InvalidCommandException | AuthenticationFailedException | LimitExceeded ex) {
            model.addAttribute("deleteOpen", true);
            error(ex, response, model);
            return thread(id, model);
        }
    }

    private void acquire(HttpServletRequest request) {
        if (!limiter.tryAcquire(ClientKeys.of(request))) {
            throw new LimitExceeded();
        }
    }

    private static void error(RuntimeException ex, HttpServletResponse response, Model model) {
        response.setStatus(ex instanceof LimitExceeded ? 429 : ex instanceof AuthenticationFailedException ? 403 : 400);
        model.addAttribute("error", ex.getMessage());
    }

    private static class LimitExceeded extends RuntimeException {
        LimitExceeded() {
            super("잠시 후 다시 시도해 주세요.");
        }
    }
}
