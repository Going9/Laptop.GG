package going9.laptopgg.ai;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class TextFacts {
    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    private static final Pattern BUDGET_RANGE = Pattern.compile(
            "(?<![\\d,])(\\d[\\d,]*(?:\\.\\d+)?)\\s*(만|천)?\\s*원?\\s*(?:~|-|–|—|부터|에서)\\s*"
                    + "(\\d[\\d,]*(?:\\.\\d+)?)\\s*(만|천)?\\s*원?",
            FLAGS);
    private static final Pattern BUDGET_MAN = Pattern.compile(
            "(?<![\\d,])(\\d[\\d,]*(?:\\.\\d+)?)\\s*(만|천)\\s*원?", FLAGS);
    private static final Pattern BUDGET_WON = Pattern.compile(
            "(?<![\\d,])(\\d[\\d,]*)\\s*원", FLAGS);
    private static final String MIXED_AMOUNT = "(?:(?:\\d[\\d,]*(?:\\.\\d+)?|[천백십])\\s*)+";
    private static final Pattern BUDGET_MIXED_RANGE = Pattern.compile(
            "(?<![\\d,])(?=[\\d,.\\s]*\\d)(?=[\\d,.\\s천백십]*[천백십])(" + MIXED_AMOUNT + "만?\\s*원?)\\s*"
                    + "(?:~|-|–|—|부터)\\s*"
                    + "(?=[\\d,.\\s]*\\d)(?=[\\d,.\\s천백십]*[천백십])(" + MIXED_AMOUNT + "만\\s*원?)",
            FLAGS);
    private static final Pattern BUDGET_MIXED = Pattern.compile(
            "(?<![\\d,])(?=[\\d,.\\s]*\\d)(?=[\\d,.\\s천백십]*[천백십])("
                    + MIXED_AMOUNT + "만\\s*원?)", FLAGS);
    private static final Pattern BUDGET_KOREAN = Pattern.compile(
            "(?<![\\d,])([영공일이삼사오육륙칠팔구십백천만]+)\\s*원", FLAGS);
    private static final Pattern BUDGET_UNITLESS_RANGE = Pattern.compile(
            "(?<![\\d,.])(\\d{2,4})\\s*(?:에서|~|-|–|—|부터)\\s*(\\d{2,4})(?![\\d,.])", FLAGS);
    private static final Pattern BUDGET_UNITLESS = Pattern.compile(
            "(?<![\\d,.])(\\d{2,4})(?![\\d,.])", FLAGS);
    private static final Pattern BUDGET_UNITLESS_KOREAN = Pattern.compile(
            "(?<![\\d가-힣])([영공일이삼사오육륙칠팔구십백천]+)(?![0-9만원])", FLAGS);
    private static final Pattern BUDGET_UNITLESS_MIXED = Pattern.compile(
            "(?<![\\d가-힣])(\\d{1,3}[십백천][0-9영공일이삼사오육륙칠팔구십백천]*)(?![0-9만원])", FLAGS);
    private static final Pattern BUDGET_RANGE_TIER = Pattern.compile(
            "(?<![\\d,])(\\d{2,4})\\s*(만\\s*원|만|원)?\\s*대(?:요|는|가|도|만|부터|까지)?(?![가-힣])(?:\\s*(초반|중반|후반))?",
            FLAGS);
    private static final Pattern BUDGET_DECIMAL_KOREAN = Pattern.compile(
            "(?<![\\d,가-힣])(\\d+\\.\\d+)\\s*([천백십])\\s*만\\s*원?", FLAGS);
    private static final Pattern SPEC_UNIT_AFTER = Pattern.compile(
            "^\\s*(?:gb|기가바이트|기가|g(?![a-z])|tb|테라바이트|테라|인치|형|inch|\"|″|kg|킬로그램|킬로|키로|그램|hz|헤르츠|mah|와트|w(?![a-z])|mm|cm|년도|년생|년|화소수|화소|만원|만|천원|천|원|%|비트|bit|명|장|개|페이지|쪽|줄|시간|분|초|회|번|배|픽셀|프레임|fps|h(?![a-z])|p(?![a-z])"
                    + "|곡|권|개월|잔|병|마리|벌|켤레|세트|박스|봉|알|점|층|칸|가지|회차|인분|그릇|걸음)",
            FLAGS);
    private static final Pattern SPEC_UNIT_BEFORE = Pattern.compile(
            "(?:밝기|용량|램|ram|메모리|저장\\s*(?:공간|용량)?|저장소|ssd|하드(?:\\s*디스크)?|디스크|주사율|화면(?:\\s*(?:크기|밝기|주사율))?|무게|배터리|해상도|모델|화소수?|그래픽(?:\\s*(?:카드|칩|성능))?|gpu|vram|rtx|gtx|radeon|라데온|arc|인텔|intel|라이젠|ryzen|스냅드래곤|ultra|코어|모니터|키|프레임|소음|점수|cpu|화질|목소리"
                    + "|맥북|갤럭시북|그램|에어|울트라|프로|씽크패드|아이디어패드|리전|옴니북|젠북|비보북|서피스|xps"
                    + "|삼성|엘지|레노버|아수스|asus|hp|델|dell|msi|에이서|acer|아이폰|아이패드|갤럭시|태블릿)\\s*(?:은|는|이|가|도|의)?\\s*[:=]?\\s*$",
            FLAGS);
    private static final Pattern BUDGET_UPPER_CONTEXT = Pattern.compile(
            "최대|까지|언더|안쪽|이하|이내|미만|전후|안\\s*넘|넘지\\s*않|넘게", FLAGS);
    private static final Pattern BUDGET_STRONG_CONTEXT = Pattern.compile(
            "예산|가격|한도|지출|쓸\\s*수|돈(?:은|이|을|도|$|\\s)|최대|까지|언더|안쪽|이하|이내|미만|안\\s*넘|넘지|넘게|넘는|넘으면|전후|만원\\s*단위"
                    + "|사이(?:요|다|$|[\\s,./!?])|선(?:에서|으로|에|쯤|정도|$|[\\s,./!?])",
            FLAGS);
    private static final Pattern BUDGET_WEAK_CONTEXT = Pattern.compile(
            "정도|있어요|있음|생각|가능|쯤|내외", FLAGS);
    private static final Pattern BUDGET_TAIL_STRONG = Pattern.compile(
            "^\\s*(?:(?:은|는|이|가|을|를|만)\\s*)?(?:까지|이하|이내|안쪽|언더|미만|사이|선|전후"
                    + "|(?:안\\s*)?넘지\\s*(?:않(?:게|아도|아|는)?|말아(?:\\s*주(?:세요|셔요|십시오)?)?|마(?:\\s*주(?:세요|셔요)?)?)"
                    + "|안\\s*넘(?:게|어|어도|는\\s*건|는|으면(?:\\s*안\\s*돼\\S*)?)"
                    + "|넘는(?:\\s*건)?|넘으면(?:\\s*안\\s*돼\\S*)?)", FLAGS);
    private static final Pattern BUDGET_TAIL_WEAK = Pattern.compile(
            "^\\s*(?:(?:은|는|이|가|을|를|만|도)\\s*)?(?:정도|쯤|있어요|있어|있음|생각|가능)", FLAGS);
    private static final Pattern BUDGET_TAIL_WEAK_OK = Pattern.compile(
            "^\\s*(?:[.,!?。;]|$|(?:요|로|면|가|이|은|는|도|만|쯤|정도|까지|하고|입|이에요|입니다|예요|해|했|돼|되|좋|괜찮|생각|예상|가능|적당|중|주세요|주|쓸|사용))",
            FLAGS);
    private static final Pattern STRONG_BUDGET_PREFIX = Pattern.compile(
            "(?:예산|가격|돈|최대)\\s*(?:은|는|이|가|을|를|도)?\\s*$", FLAGS);
    private static final Pattern BUDGET_TAIL_BARE = Pattern.compile(
            "^\\s*(?:인데|이고|이면|이라|이에요|입니다|이요|예요|요|은|는|이|가|을|를|만|로|면|하고|[.,!?。;]|$)",
            FLAGS);
    private static final Pattern BUDGET_WEAK_PREFIX = Pattern.compile("한|대략|약|총|그냥");
    private static final Pattern REJECTED_SPEC = Pattern.compile(
            "^\\s*(?:은|는|이|가|도|을|를)?\\s*(?:필요\\s*없|없어도\\s*(?:돼|되|괜찮|상관)?|빼고|말고|제외|싫|안\\s*(?:필요|돼|되)|불필요)",
            FLAGS);

    private static final Pattern RAM_CONTEXT_BEFORE = Pattern.compile(
            "(?:램|ram|메모리)\\s*(?:은|는|이|가|을|를|:|도)?\\s*(\\d{1,3})\\s*"
                    + "(?:gb|기가바이트|기가|g(?![a-z]))",
            FLAGS);
    private static final Pattern RAM_CONTEXT_AFTER = Pattern.compile(
            "(?<![\\d,])(\\d{1,3})\\s*(?:gb|기가바이트|기가|g(?![a-z]))\\s*(?:램|ram|메모리)",
            FLAGS);
    private static final Pattern RAM_CONTEXT_BARE = Pattern.compile(
            "(?:램|ram|메모리)\\s*(?:은|는|이|가|을|를|:|도)?\\s*(\\d{1,3})(?!\\s*(?:gb|기가|인치|형|만|원|kg|g\\b))",
            FLAGS);
    private static final Pattern GB_VALUE = Pattern.compile(
            "(?<![\\d,])(\\d{1,4})\\s*(?:gb|기가바이트|기가|g(?![a-z]))", FLAGS);
    private static final Pattern TB_VALUE = Pattern.compile(
            "(?<![\\d,])(\\d+(?:\\.\\d+)?)\\s*(?:tb|테라바이트|테라)(?![a-z])", FLAGS);
    private static final Pattern STORAGE_CONTEXT_BEFORE = Pattern.compile(
            "(?:저장\\s*(?:공간|용량)?|저장소|ssd|하드(?:\\s*디스크)?|디스크)\\s*"
                    + "(?:은|는|이|가|을|를|:)?\\s*(\\d+(?:\\.\\d+)?)\\s*"
                    + "(?:gb|기가바이트|기가|g(?![a-z]))",
            FLAGS);
    private static final Pattern STORAGE_CONTEXT_AFTER = Pattern.compile(
            "(?<![\\d,])(\\d+(?:\\.\\d+)?)\\s*(?:gb|기가바이트|기가|g(?![a-z]))\\s*"
                    + "(?:ssd|저장|하드|디스크)",
            FLAGS);
    private static final Pattern STORAGE_HINT = Pattern.compile(
            "ssd|저장|하드|디스크|용량", FLAGS);
    private static final Pattern RAM_HINT = Pattern.compile("램|ram|메모리", FLAGS);
    private static final Pattern GRAPHICS_HINT = Pattern.compile(
            "gddr|vram|rtx|gtx|radeon|arc\\s|그래픽|gpu|비디오", FLAGS);

    private static final Pattern KG_VALUE = Pattern.compile(
            "(?<![\\d,])(\\d{1,2}(?:\\.\\d{1,2})?)\\s*(?:kg|킬로그램|킬로|키로)(?![a-z])", FLAGS);
    private static final Pattern GRAM_VALUE = Pattern.compile(
            "(?<![\\d,])(\\d{1,4}(?:,\\d{3})?)\\s*(g|그램)(?![a-z])", FLAGS);
    private static final Pattern LOWER_BOUND_AFTER = Pattern.compile(
            "^\\s*(?:이상|초과|넘|부터|최소)", FLAGS);
    private static final Pattern LOWER_BOUND_BEFORE = Pattern.compile(
            "(?:최소|적어도|최저)\\s*$", FLAGS);

    private static final Pattern SCREEN_RANGE = Pattern.compile(
            "(?<!\\d)(\\d{1,2}(?:\\.\\d{1,2})?)\\s*(?:인치|형|inch)?\\s*(?:~|-|–|부터)\\s*"
                    + "(\\d{1,2}(?:\\.\\d{1,2})?)\\s*(?:인치|형|inch|\"|″)",
            FLAGS);
    private static final Pattern SCREEN_SINGLE = Pattern.compile(
            "(?<!\\d)(\\d{1,2}(?:\\.\\d{1,2})?)\\s*(?:인치|형|inch|\"|″)", FLAGS);
    private static final Pattern SCREEN_LOWER_AFTER = Pattern.compile(
            "^\\s*(?:이상|초과|넘|부터|최소)", FLAGS);
    private static final Pattern SCREEN_UPPER_AFTER = Pattern.compile(
            "^\\s*(?:이하|미만|이내|안|까지|최대)", FLAGS);
    private static final Pattern SCREEN_LOWER_BEFORE = Pattern.compile(
            "(?:최소|적어도|최저)\\s*$", FLAGS);
    private static final Pattern SCREEN_UPPER_BEFORE = Pattern.compile(
            "(?:최대|많아야)\\s*$", FLAGS);

    private static final Pattern UPGRADE_FALSE = Pattern.compile(
            "(?:램|ram|메모리)[^.!?。\\n]{0,20}(?:증설|추가|업그레이드|교체|확장)\\s*"
                    + "(?:이|가|은|는)?\\s*(?:불가|불가능|안\\s*됨|안됨|안\\s*돼|안돼|어렵|없음|되지\\s*않|못\\s*함)"
                    + "|(?:온보드|온\\s*보드|onboard)(?!\\s*(?:아님|아니|아닙))"
                    + "|(?:램|ram|메모리)[^.!?。\\n]{0,15}(?:온보드|일체형)",
            FLAGS);
    private static final Pattern UPGRADE_TRUE = Pattern.compile(
            "(?:램|ram|메모리)[^.!?。\\n]{0,20}(?:증설|추가|업그레이드|교체|확장)\\s*"
                    + "(?:이|가|은|는)?\\s*(?:가능|됨|할\\s*수|가능함|있음)",
            FLAGS);

    private static final Pattern WON_UNIT = Pattern.compile(
            "(?<![\\d,])(\\d[\\d,]*(?:\\.\\d+)?)\\s*(만원|만\\s+원|천원|천\\s+원|원)", FLAGS);
    private static final Pattern BUDGET_AMOUNT_DIGITS = Pattern.compile(
            "(?<![\\d,])(\\d{1,9})(?![\\d,])", FLAGS);
    private static final Pattern BUDGET_AMOUNT_KOREAN = Pattern.compile(
            "(?<![0-9가-힣])([영공일이삼사오육륙칠팔구십백천만원]+)", FLAGS);
    private static final Pattern BUDGET_AMOUNT_MIXED = Pattern.compile(
            "(?<![0-9가-힣])((?:\\d{1,3}[십백천만])+\\s*원?)", FLAGS);

    private TextFacts() {
    }

    static BudgetHit findBudget(String text) {
        List<BudgetHit> candidates = new ArrayList<>();
        boolean[] consumed = new boolean[text.length()];
        Matcher range = BUDGET_RANGE.matcher(text);
        while (range.find()) {
            String matched = range.group();
            if (!matched.contains("원") && !matched.contains("만") && !matched.contains("천")) {
                continue;
            }
            long factor = factor(range.group(4) != null ? range.group(4) : range.group(2));
            Long value = parseNumber(range.group(3), factor);
            if (value != null && validBudget(value)) {
                candidates.add(new BudgetHit(range.start(), range.end(), value.intValue(), budgetScore(text, range.start(), range.end())));
                markConsumed(consumed, range.start(), range.end());
            }
        }
        collectDecimalKoreanBudget(text, consumed, candidates);
        collectKoreanBudget(text, BUDGET_MIXED_RANGE, 2, consumed, candidates);
        collectKoreanBudget(text, BUDGET_MIXED, 1, consumed, candidates);
        collectKoreanBudget(text, BUDGET_KOREAN, 1, consumed, candidates);
        collectTierBudget(text, consumed, candidates);
        collectBudget(text, BUDGET_MAN, consumed, candidates, 1);
        collectBudget(text, BUDGET_WON, consumed, candidates, 1);
        collectUnitlessRange(text, consumed, candidates);
        collectUnitlessBudget(text, consumed, candidates);
        if (candidates.isEmpty()) {
            return null;
        }
        return candidates.stream()
                .max(Comparator.comparingInt(BudgetHit::score)
                        .thenComparingInt(BudgetHit::start))
                .orElse(null);
    }

    private static void collectUnitlessRange(
            String text,
            boolean[] consumed,
            List<BudgetHit> candidates
    ) {
        Matcher matcher = BUDGET_UNITLESS_RANGE.matcher(text);
        while (matcher.find()) {
            if (overlaps(consumed, matcher.start(), matcher.end())) {
                continue;
            }
            Integer lower = parseInteger(matcher.group(1));
            Integer upper = parseInteger(matcher.group(2));
            if (lower == null || upper == null
                    || !validUnitlessMan(lower) || !validUnitlessMan(upper)) {
                continue;
            }
            if (specNumber(text, matcher.start(), matcher.start() + matcher.group(1).length())
                    || specNumber(text, matcher.end() - matcher.group(2).length(), matcher.end())) {
                continue;
            }
            if ((!hasStrongBudgetPrefix(text, matcher.start()) && !hasAllowedBudgetTail(text, matcher.end()))
                    || !hasUnitlessBudgetContext(text, matcher.start(), matcher.end(), true)) {
                continue;
            }
            long value = Math.max(lower, upper) * 10_000L;
            if (!validBudget(value)) {
                continue;
            }
            candidates.add(new BudgetHit(matcher.start(), matcher.end(), (int) value,
                    budgetScore(text, matcher.start(), matcher.end())));
            markConsumed(consumed, matcher.start(), matcher.end());
        }
    }

    private static void collectUnitlessBudget(
            String text,
            boolean[] consumed,
            List<BudgetHit> candidates
    ) {
        Matcher digits = BUDGET_UNITLESS.matcher(text);
        while (digits.find()) {
            if (overlaps(consumed, digits.start(), digits.end())) {
                continue;
            }
            Integer number = parseInteger(digits.group(1));
            if (number == null || !validUnitlessMan(number)) {
                continue;
            }
            if (!isUnitlessBudgetAllowed(text, digits.start(), digits.end(), number, false)) {
                continue;
            }
            candidates.add(new BudgetHit(digits.start(), digits.end(), number * 10_000,
                    budgetScore(text, digits.start(), digits.end())));
            markConsumed(consumed, digits.start(), digits.end());
        }
        Matcher korean = BUDGET_UNITLESS_KOREAN.matcher(text);
        while (korean.find()) {
            if (overlaps(consumed, korean.start(), korean.end())) {
                continue;
            }
            Long number = parseKoreanAmount(korean.group(1));
            if (number == null || number < 50 || number > 1000) {
                continue;
            }
            if (!isUnitlessBudgetAllowed(text, korean.start(), korean.end(), number.intValue(), false)) {
                continue;
            }
            long value = number * 10_000L;
            if (!validBudget(value)) {
                continue;
            }
            candidates.add(new BudgetHit(korean.start(), korean.end(), (int) value,
                    budgetScore(text, korean.start(), korean.end())));
            markConsumed(consumed, korean.start(), korean.end());
        }
        Matcher mixed = BUDGET_UNITLESS_MIXED.matcher(text);
        while (mixed.find()) {
            if (overlaps(consumed, mixed.start(), mixed.end())) {
                continue;
            }
            Long number = parseKoreanAmount(mixed.group(1));
            if (number == null || number < 50 || number > 1000) {
                continue;
            }
            if (!isUnitlessBudgetAllowed(text, mixed.start(), mixed.end(), number.intValue(), false)) {
                continue;
            }
            long value = number * 10_000L;
            if (!validBudget(value)) {
                continue;
            }
            candidates.add(new BudgetHit(mixed.start(), mixed.end(), (int) value,
                    budgetScore(text, mixed.start(), mixed.end())));
            markConsumed(consumed, mixed.start(), mixed.end());
        }
    }

    private static void collectDecimalKoreanBudget(
            String text,
            boolean[] consumed,
            List<BudgetHit> candidates
    ) {
        Matcher matcher = BUDGET_DECIMAL_KOREAN.matcher(text);
        while (matcher.find()) {
            if (overlaps(consumed, matcher.start(), matcher.end())) {
                continue;
            }
            Double number = parseDouble(matcher.group(1));
            if (number == null) {
                continue;
            }
            long unit = switch (matcher.group(2)) {
                case "천" -> 1_000L;
                case "백" -> 100L;
                default -> 10L;
            };
            long value = Math.round(number * unit * 10_000L);
            if (!validBudget(value)) {
                continue;
            }
            candidates.add(new BudgetHit(matcher.start(), matcher.end(), (int) value,
                    budgetScore(text, matcher.start(), matcher.end())));
            markConsumed(consumed, matcher.start(), matcher.end());
        }
    }

    private static void collectTierBudget(
            String text,
            boolean[] consumed,
            List<BudgetHit> candidates
    ) {
        Matcher matcher = BUDGET_RANGE_TIER.matcher(text);
        while (matcher.find()) {
            if (overlaps(consumed, matcher.start(), matcher.end())) {
                continue;
            }
            Integer number = parseInteger(matcher.group(1));
            if (number == null) {
                continue;
            }
            boolean hasWon = matcher.group(2) != null;
            String suffix = matcher.group(3);
            if (hasWon) {
                if (number < 40 || number > 1000) {
                    continue;
                }
            } else if (number < 100 || number > 900 || suffix == null) {
                continue;
            }
            if (specNumber(text, matcher.start(), matcher.end())) {
                continue;
            }
            long step = number % 100 == 0 ? 100 : 10;
            long offset = suffix == null || suffix.equals("후반") ? step
                    : suffix.equals("초반") ? step * 3 / 10 : step * 6 / 10;
            long value = (number + offset) * 10_000L;
            if (!validBudget(value)) {
                continue;
            }
            candidates.add(new BudgetHit(matcher.start(), matcher.end(), (int) value,
                    budgetScore(text, matcher.start(), matcher.end())));
            markConsumed(consumed, matcher.start(), matcher.end());
        }
    }

    private static boolean validUnitlessMan(int number) {
        return number >= 50 && number <= 1000;
    }

    private static boolean isUnitlessBudgetAllowed(
            String text,
            int start,
            int end,
            int number,
            boolean range
    ) {
        if (specNumber(text, start, end)) {
            return false;
        }
        boolean strongPrefix = hasStrongBudgetPrefix(text, start);
        if (!strongPrefix && !hasAllowedBudgetTail(text, end)) {
            return false;
        }
        if (hasUnitlessBudgetContext(text, start, end, range)) {
            return true;
        }
        return !range && isStandaloneEndBudget(text, start, end, number);
    }

    private static boolean hasStrongBudgetPrefix(String text, int start) {
        String before = text.substring(Math.max(0, start - 12), start);
        return STRONG_BUDGET_PREFIX.matcher(before).find();
    }

    private static boolean isStandaloneEndBudget(String text, int start, int end, int number) {
        if (number < 100 || number > 500) {
            return false;
        }
        String tail = text.substring(end);
        if (!tail.matches("\\s*(?:이요|예요|요|입니다|이에요)?\\s*[.,!?。~]*\\s*")) {
            return false;
        }
        String before = text.substring(Math.max(0, start - 12), start);
        if (before.matches(".*(?:[~\\-–—]|부터|에서)\\s*$")) {
            return false;
        }
        return !specNumber(text, start, end);
    }

    private static boolean hasAllowedBudgetTail(String text, int end) {
        String tail = text.substring(end);
        if (BUDGET_TAIL_STRONG.matcher(tail).find()) {
            return true;
        }
        Matcher weak = BUDGET_TAIL_WEAK.matcher(tail);
        if (weak.find()) {
            return BUDGET_TAIL_WEAK_OK.matcher(tail.substring(weak.end())).find();
        }
        return BUDGET_TAIL_BARE.matcher(tail).find();
    }

    private static boolean hasUnitlessBudgetContext(String text, int start, int end, boolean range) {
        String around = text.substring(Math.max(0, start - 12), Math.min(text.length(), end + 10));
        if (BUDGET_STRONG_CONTEXT.matcher(around).find()) {
            return true;
        }
        if (!range && !BUDGET_WEAK_CONTEXT.matcher(around).find()) {
            return false;
        }
        return isAtClauseStartOrApprox(text, start);
    }

    private static boolean isAtClauseStartOrApprox(String text, int start) {
        int clauseStart = start;
        while (clauseStart > 0) {
            char ch = text.charAt(clauseStart - 1);
            if (".,!?。\n,;".indexOf(ch) >= 0) {
                break;
            }
            clauseStart--;
        }
        String prefix = text.substring(clauseStart, start).strip();
        if (prefix.isEmpty() || BUDGET_WEAK_PREFIX.matcher(prefix).matches()
                || prefix.endsWith("로")) {
            return true;
        }
        return prefix.matches(".*(?:이고|인데|는데|하지만|하니|해서|하며|하면|지만|면서)\\s*");
    }

    private static boolean specNumber(String text, int start, int end) {
        String before = text.substring(Math.max(0, start - 12), start);
        String after = text.substring(end, Math.min(text.length(), end + 10));
        return SPEC_UNIT_BEFORE.matcher(before).find() || SPEC_UNIT_AFTER.matcher(after).find();
    }

    private static boolean rejectedSpec(String text, int end) {
        String after = text.substring(end, Math.min(text.length(), end + 16));
        return REJECTED_SPEC.matcher(after).find();
    }

    private static void collectBudget(
            String text,
            Pattern pattern,
            boolean[] consumed,
            List<BudgetHit> candidates,
            int group
    ) {
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            if (overlaps(consumed, matcher.start(), matcher.end())) {
                continue;
            }
            long factor = pattern == BUDGET_MAN ? factor(matcher.group(2)) : 1L;
            Long value = parseNumber(matcher.group(group), factor);
            if (value == null || !validBudget(value)) {
                continue;
            }
            candidates.add(new BudgetHit(matcher.start(), matcher.end(), value.intValue(),
                    budgetScore(text, matcher.start(), matcher.end())));
            markConsumed(consumed, matcher.start(), matcher.end());
        }
    }

    private static void collectKoreanBudget(
            String text,
            Pattern pattern,
            int group,
            boolean[] consumed,
            List<BudgetHit> candidates
    ) {
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            if (overlaps(consumed, matcher.start(), matcher.end())) {
                continue;
            }
            String raw = matcher.group(group);
            if (raw.equals("만") || raw.equals("천") || raw.equals("백") || raw.equals("십")) {
                continue;
            }
            Long value = parseKoreanAmount(raw);
            if (value == null || !validBudget(value)) {
                continue;
            }
            candidates.add(new BudgetHit(matcher.start(), matcher.end(), value.intValue(),
                    budgetScore(text, matcher.start(), matcher.end())));
            markConsumed(consumed, matcher.start(), matcher.end());
        }
    }

    private static long factor(String unit) {
        if (unit == null) {
            return 1L;
        }
        if (unit.equals("만")) {
            return 10_000L;
        }
        if (unit.equals("천")) {
            return 1_000L;
        }
        return 1L;
    }

    private static Long parseNumber(String raw, long factor) {
        try {
            String cleaned = raw.replace(",", "");
            double value = Double.parseDouble(cleaned) * factor;
            if (!Double.isFinite(value) || value <= 0) {
                return null;
            }
            return Math.round(value);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static boolean validBudget(long value) {
        return value >= 10_000L && value <= 1_000_000_000L && value <= Integer.MAX_VALUE;
    }

    private static int budgetScore(String text, int start, int end) {
        String around = text.substring(Math.max(0, start - 12), Math.min(text.length(), end + 10));
        if (BUDGET_UPPER_CONTEXT.matcher(around).find()) {
            return 3;
        }
        if (BUDGET_STRONG_CONTEXT.matcher(around).find()) {
            return 2;
        }
        if (BUDGET_WEAK_CONTEXT.matcher(around).find()) {
            return 1;
        }
        return 0;
    }

    static Long parseKoreanAmount(String raw) {
        long total = 0;
        long section = 0;
        long current = 0;
        boolean any = false;
        boolean asciiDigits = false;
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            if (ch == ',' || ch == '원' || Character.isWhitespace(ch)) {
                continue;
            }
            if (ch >= '0' && ch <= '9') {
                int digit = ch - '0';
                current = asciiDigits ? current * 10 + digit : digit;
                asciiDigits = true;
                any = true;
                continue;
            }
            int digit = koreanDigit(ch);
            if (digit >= 0) {
                if (digit == 0 && current == 0) {
                    any = true;
                }
                current = digit;
                asciiDigits = false;
                any = true;
                continue;
            }
            long unit = switch (ch) {
                case '십' -> 10L;
                case '백' -> 100L;
                case '천' -> 1_000L;
                default -> -1L;
            };
            if (unit > 0) {
                section += (current == 0 ? 1 : current) * unit;
                current = 0;
                asciiDigits = false;
                any = true;
                continue;
            }
            if (ch == '만') {
                long value = section + current;
                total += (value == 0 ? 1 : value) * 10_000L;
                section = 0;
                current = 0;
                asciiDigits = false;
                any = true;
                continue;
            }
            return null;
        }
        if (!any) {
            return null;
        }
        long result = total + section + current;
        return result > 0 ? result : null;
    }

    private static int koreanDigit(char ch) {
        return switch (ch) {
            case '영', '공' -> 0;
            case '일' -> 1;
            case '이' -> 2;
            case '삼' -> 3;
            case '사' -> 4;
            case '오' -> 5;
            case '육', '륙' -> 6;
            case '칠' -> 7;
            case '팔' -> 8;
            case '구' -> 9;
            default -> -1;
        };
    }

    static List<NumberHit> findRam(String text) {
        List<NumberHit> hits = new ArrayList<>();
        boolean[] consumed = new boolean[text.length()];
        collectNumberPattern(text, RAM_CONTEXT_BEFORE, 1, consumed, hits, 4, 256);
        collectNumberPattern(text, RAM_CONTEXT_AFTER, 1, consumed, hits, 4, 256);
        collectNumberPattern(text, RAM_CONTEXT_BARE, 1, consumed, hits, 4, 256);
        Matcher matcher = GB_VALUE.matcher(text);
        while (matcher.find()) {
            if (overlaps(consumed, matcher.start(), matcher.end())) {
                continue;
            }
            Integer value = parseInteger(matcher.group(1));
            if (value == null || value < 4 || value > 128) {
                continue;
            }
            if (nearby(text, matcher.start(), matcher.end(), STORAGE_HINT, 12, 8)
                    || nearby(text, matcher.start(), matcher.end(), GRAPHICS_HINT, 16, 8)) {
                continue;
            }
            hits.add(new NumberHit(matcher.start(), matcher.end(), value));
            markConsumed(consumed, matcher.start(), matcher.end());
        }
        hits.removeIf(hit -> rejectedSpec(text, hit.end()));
        hits.sort(Comparator.comparingInt(NumberHit::start));
        return hits;
    }

    static List<NumberHit> findStorage(String text) {
        List<NumberHit> hits = new ArrayList<>();
        boolean[] consumed = new boolean[text.length()];
        Matcher tb = TB_VALUE.matcher(text);
        while (tb.find()) {
            Double numeric = parseDouble(tb.group(1));
            if (numeric == null) {
                continue;
            }
            long value = Math.round(numeric * 1024.0);
            if (value < 128 || value > 8192) {
                continue;
            }
            hits.add(new NumberHit(tb.start(), tb.end(), (int) value));
            markConsumed(consumed, tb.start(), tb.end());
        }
        collectNumberPattern(text, STORAGE_CONTEXT_BEFORE, 1, consumed, hits, 128, 8192);
        collectNumberPattern(text, STORAGE_CONTEXT_AFTER, 1, consumed, hits, 128, 8192);
        Matcher matcher = GB_VALUE.matcher(text);
        while (matcher.find()) {
            if (overlaps(consumed, matcher.start(), matcher.end())) {
                continue;
            }
            Integer value = parseInteger(matcher.group(1));
            if (value == null || value < 128 || value > 8192) {
                continue;
            }
            if (value < 256 && nearby(text, matcher.start(), matcher.end(), RAM_HINT, 12, 8)) {
                continue;
            }
            hits.add(new NumberHit(matcher.start(), matcher.end(), value));
            markConsumed(consumed, matcher.start(), matcher.end());
        }
        hits.removeIf(hit -> rejectedSpec(text, hit.end()));
        hits.sort(Comparator.comparingInt(NumberHit::start));
        return hits;
    }

    private static void collectNumberPattern(
            String text,
            Pattern pattern,
            int group,
            boolean[] consumed,
            List<NumberHit> hits,
            int min,
            int max
    ) {
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            if (overlaps(consumed, matcher.start(), matcher.end())) {
                continue;
            }
            Double numeric = parseDouble(matcher.group(group));
            if (numeric == null) {
                continue;
            }
            long value = Math.round(numeric);
            if (value < min || value > max) {
                continue;
            }
            hits.add(new NumberHit(matcher.start(), matcher.end(), (int) value));
            markConsumed(consumed, matcher.start(), matcher.end());
        }
    }

    static List<WeightHit> findWeight(String text) {
        List<WeightHit> hits = new ArrayList<>();
        Matcher kg = KG_VALUE.matcher(text);
        while (kg.find()) {
            Double value = parseDouble(kg.group(1));
            addWeightHit(text, hits, kg.start(), kg.end(), value);
        }
        Matcher grams = GRAM_VALUE.matcher(text);
        while (grams.find()) {
            String raw = grams.group(1).replace(",", "");
            Double value = parseDouble(raw);
            if (value != null
                    && !(grams.group(2).equals("그램") && value >= 2020 && value <= 2039)) {
                addWeightHit(text, hits, grams.start(), grams.end(), value / 1000.0);
            }
        }
        hits.sort(Comparator.comparingInt(WeightHit::start));
        return hits;
    }

    private static void addWeightHit(
            String text,
            List<WeightHit> hits,
            int start,
            int end,
            Double value
    ) {
        if (value == null || value < 0.5 || value > 5.0 || rejectedSpec(text, end)) {
            return;
        }
        String after = text.substring(end, Math.min(text.length(), end + 8));
        String before = text.substring(Math.max(0, start - 8), start);
        boolean lower = LOWER_BOUND_AFTER.matcher(after).find()
                || LOWER_BOUND_BEFORE.matcher(before).find();
        hits.add(new WeightHit(start, end, value, lower));
    }

    static ScreenResult findScreen(String text) {
        List<ScreenPart> parts = new ArrayList<>();
        List<ScreenHit> spans = new ArrayList<>();
        boolean[] consumed = new boolean[text.length()];
        Matcher range = SCREEN_RANGE.matcher(text);
        while (range.find()) {
            Double lower = parseDouble(range.group(1));
            Double upper = parseDouble(range.group(2));
            if (lower == null || upper == null) {
                continue;
            }
            int min = screenInt(lower);
            int max = screenInt(upper);
            if (min > max) {
                int swap = min;
                min = max;
                max = swap;
            }
            if (validScreen(min) && validScreen(max)) {
                parts.add(new ScreenPart(min, max, true, true));
                spans.add(new ScreenHit(range.start(), range.end(), min, max));
                markConsumed(consumed, range.start(), range.end());
            }
        }
        Matcher single = SCREEN_SINGLE.matcher(text);
        while (single.find()) {
            if (overlaps(consumed, single.start(), single.end())) {
                continue;
            }
            Double value = parseDouble(single.group(1));
            if (value == null) {
                continue;
            }
            int screen = screenInt(value);
            if (!validScreen(screen)) {
                continue;
            }
            String after = text.substring(single.end(), Math.min(text.length(), single.end() + 10));
            String before = text.substring(Math.max(0, single.start() - 10), single.start());
            boolean lower = SCREEN_LOWER_AFTER.matcher(after).find()
                    || SCREEN_LOWER_BEFORE.matcher(before).find();
            boolean upper = SCREEN_UPPER_AFTER.matcher(after).find()
                    || SCREEN_UPPER_BEFORE.matcher(before).find();
            if (lower && upper) {
                lower = false;
                upper = false;
            }
            ScreenPart part;
            if (lower) {
                part = new ScreenPart(screen, null, true, false);
            } else if (upper) {
                part = new ScreenPart(null, screen, false, true);
            } else {
                part = new ScreenPart(screen, screen, true, true);
            }
            parts.add(part);
            spans.add(new ScreenHit(single.start(), single.end(), part.min(), part.max()));
            markConsumed(consumed, single.start(), single.end());
        }
        Integer min = null;
        Integer max = null;
        for (ScreenPart part : parts) {
            if (part.min != null) {
                min = min == null ? part.min : Math.max(min, part.min);
            }
            if (part.max != null) {
                max = max == null ? part.max : Math.min(max, part.max);
            }
        }
        if (min != null && max != null && min > max) {
            max = null;
        }
        return new ScreenResult(min, max, List.copyOf(spans));
    }

    private static int screenInt(double value) {
        return (int) Math.floor(value + 1e-9);
    }

    private static boolean validScreen(int value) {
        return value >= 10 && value <= 18;
    }

    static UpgradeHit findRamUpgradeable(String text) {
        Matcher falseMatch = UPGRADE_FALSE.matcher(text);
        if (falseMatch.find()) {
            return new UpgradeHit(false, falseMatch.start(), falseMatch.end());
        }
        Matcher trueMatch = UPGRADE_TRUE.matcher(text);
        if (trueMatch.find()) {
            return new UpgradeHit(true, trueMatch.start(), trueMatch.end());
        }
        return null;
    }

    static boolean hasWonUnit(String text, long won) {
        if (text == null) {
            return false;
        }
        Matcher matcher = WON_UNIT.matcher(text);
        while (matcher.find()) {
            String unit = matcher.group(2).replaceAll("\\s+", "");
            BigDecimal number;
            try {
                number = new BigDecimal(matcher.group(1).replace(",", ""));
            } catch (NumberFormatException ex) {
                continue;
            }
            BigDecimal value = switch (unit) {
                case "만원" -> number.multiply(BigDecimal.valueOf(10_000));
                case "천원" -> number.multiply(BigDecimal.valueOf(1_000));
                default -> number;
            };
            if (value.compareTo(BigDecimal.valueOf(won)) == 0) {
                return true;
            }
        }
        return false;
    }

    static boolean hasBudgetAmount(String text, long won) {
        if (text == null || won <= 0) {
            return false;
        }
        if (hasWonUnit(text, won)) {
            return true;
        }
        Matcher digits = BUDGET_AMOUNT_DIGITS.matcher(text);
        while (digits.find()) {
            if (specNumber(text, digits.start(), digits.end())) {
                continue;
            }
            Long parsed = parseLong(digits.group(1).replace(",", ""));
            if (parsed != null && matchesAmount(digits.group(1), parsed, won)) {
                return true;
            }
        }
        Matcher mixed = BUDGET_AMOUNT_MIXED.matcher(text);
        while (mixed.find()) {
            if (specNumber(text, mixed.start(), mixed.end())) {
                continue;
            }
            String raw = mixed.group(1);
            Long parsed = parseKoreanAmount(raw);
            if (parsed != null && matchesAmount(raw, parsed, won)) {
                return true;
            }
        }
        Matcher korean = BUDGET_AMOUNT_KOREAN.matcher(text);
        while (korean.find()) {
            if (specNumber(text, korean.start(), korean.end())) {
                continue;
            }
            String raw = korean.group(1);
            for (int attempt = 0; attempt <= 2 && !raw.isEmpty(); attempt++) {
                Long parsed = parseKoreanAmount(raw);
                if (parsed != null && matchesAmount(raw, parsed, won)) {
                    return true;
                }
                char last = raw.charAt(raw.length() - 1);
                if ("이가는은도을를".indexOf(last) < 0) {
                    break;
                }
                raw = raw.substring(0, raw.length() - 1);
            }
        }
        return false;
    }

    private static boolean matchesAmount(String raw, long parsed, long won) {
        if (parsed == won) {
            return true;
        }
        boolean hasUnit = raw.contains("만") || raw.contains("원");
        return !hasUnit && parsed >= 40 && parsed <= 1000 && parsed * 10_000L == won;
    }

    private static Long parseLong(String raw) {
        try {
            return Long.valueOf(raw);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static void markConsumed(boolean[] consumed, int start, int end) {
        for (int i = Math.max(0, start); i < Math.min(consumed.length, end); i++) {
            consumed[i] = true;
        }
    }

    private static boolean overlaps(boolean[] consumed, int start, int end) {
        for (int i = Math.max(0, start); i < Math.min(consumed.length, end); i++) {
            if (consumed[i]) {
                return true;
            }
        }
        return false;
    }

    private static boolean nearby(
            String text,
            int start,
            int end,
            Pattern pattern,
            int before,
            int after
    ) {
        String around = text.substring(Math.max(0, start - before), Math.min(text.length(), end + after));
        return pattern.matcher(around).find();
    }

    private static Integer parseInteger(String raw) {
        try {
            return Integer.valueOf(raw.replace(",", "").trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Double parseDouble(String raw) {
        try {
            double value = Double.parseDouble(raw.replace(",", "").trim());
            return Double.isFinite(value) ? value : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    record BudgetHit(int start, int end, int value, int score) {
    }

    record NumberHit(int start, int end, int value) {
    }

    record WeightHit(int start, int end, double value, boolean lowerBound) {
    }

    record UpgradeHit(boolean value, int start, int end) {
    }

    record ScreenHit(int start, int end, Integer min, Integer max) {
    }

    record ScreenResult(Integer min, Integer max, List<ScreenHit> hits) {
    }

    private record ScreenPart(Integer min, Integer max, boolean explicitMin, boolean explicitMax) {
    }

}
