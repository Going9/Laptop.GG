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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.Clock;

@PageController
public class QuestionPageController {
    private final QuestionService questions;
    private final QuestionProducts products;
    private final AiCallLimiter limiter;
    private final QuestionContext context;
    private final MyQuestions mine;

    public QuestionPageController(QuestionService questions, QuestionProducts products, Clock clock, QuestionContext context, MyQuestions mine) {
        this.context = context;
        this.mine = mine;
        this.questions = questions;
        this.products = products;
        this.limiter = new AiCallLimiter(clock);
    }

    @GetMapping("/questions")
    public String list(@RequestParam(defaultValue = "1") int page, Model model,
                       HttpServletRequest request, HttpServletResponse response) {
        mine.show(request, response, model);
        model.addAttribute("listing", questions.list(page, false));
        model.addAttribute("seo", new CatalogSeo("직접 문의 | LaptopGG",
                "전문 큐레이터에게 직접 물어보세요", CatalogSeo.SITE_ORIGIN + "/questions"));
        return "questions";
    }

    @GetMapping("/questions/new")
    public String newQuestion(HttpServletRequest request, Model model) {
        var attachment = context.fromRequest(request);
        if (!attachment.present()) {
            return "redirect:/questions";
        }
        return newForm(attachment, model);
    }

    private String newForm(QuestionContext.Attachment attachment, Model model) {
        model.addAttribute("attachment", attachment);
        model.addAttribute("noindex", true);
        if (!model.containsAttribute("title")) {
            model.addAttribute("title", attachment.defaultTitle());
        }
        return "question-new";
    }

    @GetMapping("/questions/{id}")
    public String thread(@PathVariable long id, Model model, HttpServletRequest request) {
        Question question = questions.get(id);
        var replies = questions.replies(id);
        boolean answered = replies.stream().anyMatch(QuestionReply::isCurator);
        model.addAttribute("attachment", context.stored(question.getLaptopIds(), question.getResultQuery()));
        model.addAttribute("ownWaiting", !answered && mine.read(request).contains(id));
        var publicReplies = products.publicReplies(replies);
        model.addAttribute("purchaseUrls", context.purchaseUrls(publicReplies));
        model.addAttribute("question", question);
        model.addAttribute("replies", publicReplies);
        model.addAttribute("answered", answered);
        model.addAttribute("noindex", !answered);
        String content = question.getContent();
        String description = answered || content.isEmpty()
                ? question.getTitle()
                : content.substring(0, Math.min(175, content.length()));
        model.addAttribute("seo", new CatalogSeo(question.getTitle() + " | LaptopGG", description,
                CatalogSeo.SITE_ORIGIN + "/questions/" + id));
        return "question-thread";
    }

    @PostMapping("/questions")
    public String create(@RequestParam(defaultValue = "") String title, @RequestParam(defaultValue = "") String content,
                         @RequestParam(defaultValue = "") String passWord, HttpServletRequest request,
                         HttpServletResponse response, Model model, RedirectAttributes flash) {
        model.addAttribute("title", title);
        model.addAttribute("content", content);
        try {
            acquire(request);
            var attachment = context.stored(request.getParameter("laptops"), request.getParameter("resultQuery"));
            long id = questions.create(title, content, passWord, attachment.laptopIds(), attachment.resultQuery());
            mine.update(request, response, id, false);
            flash.addFlashAttribute("questionPosted", true);
            return "redirect:/questions/" + id;
        } catch (InvalidCommandException | AuthenticationFailedException | LimitExceeded ex) {
            error(ex, response, model);
            if (request.getParameter("attachedForm") != null) {
                return newForm(context.stored(request.getParameter("laptops"), request.getParameter("resultQuery")), model);
            }
            return list(1, model, request, response);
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
            return thread(id, model, request);
        }
    }

    @PostMapping("/questions/{id}/delete")
    public String delete(@PathVariable long id, @RequestParam(defaultValue = "") String passWord,
                         HttpServletRequest request, HttpServletResponse response, Model model) {
        try {
            acquire(request);
            questions.delete(id, passWord);
            mine.update(request, response, id, true);
            return "redirect:/questions";
        } catch (InvalidCommandException | AuthenticationFailedException | LimitExceeded ex) {
            model.addAttribute("deleteOpen", true);
            error(ex, response, model);
            return thread(id, model, request);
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
