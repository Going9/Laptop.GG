package going9.laptopgg.ai;

import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.Priority;
import going9.laptopgg.recommendation.Purpose;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class NeedsRules {
    private static final Pattern MUST = Pattern.compile("꼭|무조건|필수|반드시|절대");

    private static final Map<Purpose, List<String>> PURPOSE_KEYWORDS = new LinkedHashMap<>();
    private static final List<ProgramKeyword> PROGRAM_KEYWORDS = List.of(
            new ProgramKeyword("롤", "롤"),
            new ProgramKeyword("발로란트", "발로란트"),
            new ProgramKeyword("발로란트", "valorant"),
            new ProgramKeyword("오버워치", "오버워치"),
            new ProgramKeyword("오버워치", "overwatch"),
            new ProgramKeyword("리그오브레전드", "리그오브레전드"),
            new ProgramKeyword("리그오브레전드", "league of legends"),
            new ProgramKeyword("스팀", "스팀"),
            new ProgramKeyword("스팀", "steam"),
            new ProgramKeyword("배그", "배그"),
            new ProgramKeyword("배그", "배틀그라운드"),
            new ProgramKeyword("배그", "pubg"),
            new ProgramKeyword("사이버펑크", "사이버펑크"),
            new ProgramKeyword("사이버펑크", "cyberpunk"),
            new ProgramKeyword("프리미어", "프리미어"),
            new ProgramKeyword("프리미어", "premiere"),
            new ProgramKeyword("포토샵", "포토샵"),
            new ProgramKeyword("포토샵", "photoshop"),
            new ProgramKeyword("일러스트레이터", "일러스트레이터"),
            new ProgramKeyword("일러스트레이터", "일러스트"),
            new ProgramKeyword("일러스트레이터", "illustrator"),
            new ProgramKeyword("피그마", "피그마"),
            new ProgramKeyword("피그마", "figma"),
            new ProgramKeyword("블렌더", "블렌더"),
            new ProgramKeyword("블렌더", "blender"),
            new ProgramKeyword("오토캐드", "오토캐드"),
            new ProgramKeyword("오토캐드", "autocad"),
            new ProgramKeyword("캐드", "캐드"),
            new ProgramKeyword("캐드", "cad"),
            new ProgramKeyword("파이썬", "파이썬"),
            new ProgramKeyword("파이썬", "python"),
            new ProgramKeyword("자바", "자바"),
            new ProgramKeyword("자바", "java"),
            new ProgramKeyword("인텔리제이", "인텔리제이"),
            new ProgramKeyword("인텔리제이", "intellij"),
            new ProgramKeyword("vscode", "vscode"),
            new ProgramKeyword("vscode", "vs code"),
            new ProgramKeyword("엑셀", "엑셀"),
            new ProgramKeyword("엑셀", "excel"),
            new ProgramKeyword("파워포인트", "파워포인트"),
            new ProgramKeyword("파워포인트", "ppt"),
            new ProgramKeyword("파워포인트", "powerpoint"),
            new ProgramKeyword("워드", "워드프로세서"),
            new ProgramKeyword("워드", "워드"),
            new ProgramKeyword("한글", "한글"),
            new ProgramKeyword("유튜브", "유튜브"),
            new ProgramKeyword("유튜브", "youtube"),
            new ProgramKeyword("다빈치", "다빈치"),
            new ProgramKeyword("다빈치", "davinci"));

    static {
        PURPOSE_KEYWORDS.put(Purpose.DOCUMENT, List.of(
                "문서", "과제", "인강", "사무", "오피스", "엑셀", "파워포인트", "ppt",
                "워드프로세서", "워드", "한글", "대학생", "대학교", "대학", "학생", "학교",
                "강의", "수업", "논문", "숙제", "레포트", "보고서", "업무", "재택근무"));
        PURPOSE_KEYWORDS.put(Purpose.CODING, List.of(
                "개발", "코딩", "프로그래밍", "프로그래머", "파이썬", "python", "자바",
                "java", "자바스크립트", "javascript", "인텔리제이", "intellij", "vscode",
                "vs code", "백엔드", "프론트엔드", "웹개발", "앱개발", "알고리즘",
                "자료구조", "도커", "소프트웨어", "컴퓨터공학", "깃", "git"));
        PURPOSE_KEYWORDS.put(Purpose.PHOTO_DESIGN, List.of(
                "포토샵", "photoshop", "디자인", "그래픽", "일러스트", "illustrator",
                "피그마", "figma", "사진", "이미지 편집", "인디자인", "indesign",
                "라이트룸", "lightroom"));
        PURPOSE_KEYWORDS.put(Purpose.VIDEO_EDIT, List.of(
                "영상", "프리미어", "premiere", "동영상", "유튜브", "youtube",
                "애프터이펙트", "after effects", "파이널컷", "final cut", "다빈치",
                "davinci", "컷편집"));
        PURPOSE_KEYWORDS.put(Purpose.LIGHT_GAME, List.of(
                "롤", "발로란트", "valorant", "오버워치", "overwatch",
                "리그오브레전드", "league of legends", "lol", "마인크래프트"));
        PURPOSE_KEYWORDS.put(Purpose.HEAVY_GAME, List.of(
                "스팀", "steam", "배그", "배틀그라운드", "pubg", "사이버펑크",
                "cyberpunk", "고사양 게임", "3a", "aaa", "엘든링", "레드데드",
                "어쌔신 크리드", "콜오브듀티", "배틀필드", "디아블로", "월드오브워크래프트"));
        PURPOSE_KEYWORDS.put(Purpose.CAD_3D, List.of(
                "캐드", "cad", "오토캐드", "autocad", "블렌더", "blender", "3d", "3디",
                "모델링", "스케치업", "sketchup", "지브러시", "zbrush", "루미온",
                "렌더링", "설계"));
    }

    private static final Pattern HOME_CARRY = Pattern.compile(
            "집에서만|집에서\\s*주로|주로\\s*집에서|재택|이동\\s*없이|외부\\s*이동\\s*없이|거의\\s*집에서",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern DAILY_CARRY = Pattern.compile(
            "통학|출퇴근|등교|출근|매일\\s*[^.!?。\\n]{0,12}(?:이동|들고|가지고|휴대|가방|다니|등교|통학|출퇴근)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern SOMETIMES_CARRY = Pattern.compile(
            "가끔[^.!?。\\n]{0,25}(?:들고|가지고|이동|휴대|외출|출장|여행|가방|다니|다님|등교|통학|나가|외부)"
                    + "|(?:들고|가지고|이동|휴대|외출|출장|여행|가방|다니|다님|등교|통학|나가|외부)"
                    + "[^.!?。\\n]{0,25}가끔",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern WINDOWS = Pattern.compile(
            "윈도우|윈도|windows|win\\s*11|win\\s*10|(?:^|[^a-z])win(?:[^a-z]|$)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern FREEDOS = Pattern.compile(
            "프리도스|free\\s*dos|freedos|(^|[^a-z])dos([^a-z]|$)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern MAC = Pattern.compile(
            "맥북|맥\\s*os|mac\\s*os|macbook|mac\\s*book|애플|"
                    + "(?<![가-힣])맥(?=$|[\\s,./!?]|"
                    + "(?:과|와|도|이|가|은|는|을|를|이랑|랑|하고|만|부터|까지|보다|처럼)(?![가-힣]))",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern OS_CONTEXT = Pattern.compile(
            "윈도우|윈도|windows|운영체제|(?<![a-z])os(?![a-z])",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern MAC_REJECT = Pattern.compile(
            "^\\s*(?:은|는|이|가|도)?\\s*(?:말고|빼고|제외|싫)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern DIRECT_SELF_INSTALL = Pattern.compile(
            "직접[^.!?。\\n]{0,12}(?:설치|셋업|깔)"
                    + "|(?:설치|셋업|깔)[^.!?。\\n]{0,10}직접"
                    + "|(?:제가|내가|스스로)[^.!?。\\n]{0,6}(?:설치|셋업|깔)"
                    + "|(?:윈도우|윈도|windows)[^.!?。\\n]{0,10}깔아",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern WINDOWS_ABSENCE_ACCEPTED = Pattern.compile(
            "(?:윈도우|윈도|windows|운영체제|(?<![a-z])os(?![a-z]))[^.!?。\\n]{0,16}"
                    + "(?:없어도|없이도|없는\\s*(?:것|제품|모델)?도?|미포함(?:도|은|는|이|가|을|를)?)"
                    + "[^.!?。\\n]{0,16}"
                    + "(?:괜찮|상관\\s*없|좋|허용|가능|돼|되|ok|fine)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern SELF_INSTALL_REJECT = Pattern.compile(
            "싫|말고|빼고|제외|불필요|별로|꺼려|꺼림|불가|않|(?<!상관)(?<!문제)(?<!관계)없|"
                    + "(?:안|못)\\s*(?:돼|되|됨|할|해|함|쓰|써|사|살|가능|원|필요|좋|고)|"
                    + "not\\s+possible|don'?t\\s+want|no\\s+need|without\\s+(?:free\\s*dos|freedos)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern WINDOWS_ABSENCE_REJECT = Pattern.compile(
            "싫|말고|빼고|제외|불필요|별로|꺼려|꺼림|불가|않|"
                    + "(?:안|못)\\s*(?:돼|되|됨|할|해|함|가능|좋|고)|"
                    + "not\\s+ok|no\\s+way|don'?t\\s+want",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern WINDOWS_LICENSE_YES = Pattern.compile(
            "(?:윈도우|windows|윈도)[^.!?。\\n]{0,14}(?:라이선스|제품키|시리얼|키(?!보드|패드|워드))"
                    + "[^.!?。\\n]{0,8}(?:있|보유|가진|가져|됨)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern WINDOWS_LICENSE_NO = Pattern.compile(
            "(?:윈도우|windows|윈도)?[^.!?。\\n]{0,14}(?:라이선스|제품키|시리얼|키(?!보드|패드|워드))"
                    + "[^.!?。\\n]{0,8}(?:없|미보유|없음)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern PERFORMANCE_PRIORITY = Pattern.compile(
            "성능\\s*(?:위주|우선|중심|최우선)|퍼포먼스|고성능\\s*(?:위주|우선)|성능이\\s*중요",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern PORTABILITY_PRIORITY = Pattern.compile(
            "휴대성\\s*(?:위주|우선|중요|최우선)|휴대\\s*(?:위주|우선)|가벼움(?:이)?\\s*(?:중요|위주|우선)|무게\\s*(?:위주|우선|중요)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern BALANCED_PRIORITY = Pattern.compile(
            "균형|밸런스|무난하게", Pattern.CASE_INSENSITIVE);

    private NeedsRules() {
    }

    static InterpretedNeeds interpret(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        TextFacts.BudgetHit budgetHit = TextFacts.findBudget(text);
        Integer budget = budgetHit == null ? null : budgetHit.value();

        LinkedHashMap<Purpose, Integer> purposeFirst = new LinkedHashMap<>();
        for (Map.Entry<Purpose, List<String>> entry : PURPOSE_KEYWORDS.entrySet()) {
            int first = Integer.MAX_VALUE;
            for (String keyword : entry.getValue()) {
                int index = findKeyword(lower, keyword);
                if (index >= 0 && index < first) {
                    first = index;
                }
            }
            if (first != Integer.MAX_VALUE) {
                purposeFirst.put(entry.getKey(), first);
            }
        }
        List<Map.Entry<Purpose, Integer>> orderedPurposes = new ArrayList<>(purposeFirst.entrySet());
        orderedPurposes.sort(Comparator.comparingInt((Map.Entry<Purpose, Integer> entry) -> entry.getValue())
                .thenComparingInt(entry -> entry.getKey().ordinal()));
        Purpose primary = orderedPurposes.isEmpty() ? null : orderedPurposes.get(0).getKey();
        List<Purpose> secondary = orderedPurposes.stream()
                .skip(1)
                .map(Map.Entry::getKey)
                .filter(purpose -> purpose != primary)
                .toList();

        Carry carry = interpretCarry(text);
        List<OsChoice> allowedOs = interpretOs(text);
        Boolean windowsLicense = interpretWindowsLicense(text);
        Priority priority = interpretPriority(text);

        List<TextFacts.WeightHit> weightHits = TextFacts.findWeight(text).stream()
                .filter(hit -> !hit.lowerBound())
                .toList();
        Double maxWeight = weightHits.isEmpty() ? null : weightHits.get(weightHits.size() - 1).value();

        List<TextFacts.NumberHit> ramHits = TextFacts.findRam(text);
        Integer minRam = ramHits.isEmpty() ? null : ramHits.get(0).value();

        TextFacts.UpgradeHit upgradeHit = TextFacts.findRamUpgradeable(text);
        Boolean ramUpgradeable = upgradeHit == null ? null : upgradeHit.value();

        List<TextFacts.NumberHit> storageHits = TextFacts.findStorage(text);
        Integer minStorage = storageHits.isEmpty() ? null : storageHits.get(0).value();

        TextFacts.ScreenResult screen = TextFacts.findScreen(text);
        Integer minScreen = screen.min();
        Integer maxScreen = screen.max();

        LinkedHashSet<String> must = new LinkedHashSet<>();
        if (maxWeight != null && mustNear(text, List.of(new Span(
                weightHits.get(weightHits.size() - 1).start(),
                weightHits.get(weightHits.size() - 1).end())))) {
            must.add("weight");
        }
        if (minRam != null && mustNear(text, List.of(new Span(
                ramHits.get(0).start(), ramHits.get(0).end())))) {
            must.add("ram");
        }
        if (ramUpgradeable != null && mustNear(text, List.of(new Span(
                upgradeHit.start(), upgradeHit.end())))) {
            must.add("ramUpgrade");
        }
        if (minStorage != null && mustNear(text, List.of(new Span(
                storageHits.get(0).start(), storageHits.get(0).end())))) {
            must.add("storage");
        }
        if ((minScreen != null || maxScreen != null) && !screen.hits().isEmpty()
                && mustNear(text, screen.hits().stream().map(hit -> new Span(hit.start(), hit.end())).toList())) {
            must.add("screen");
        }

        List<String> programs = extractPrograms(lower);
        List<Question> questions = questions(budget, primary, carry, allowedOs);
        return new InterpretedNeeds(
                budget,
                primary,
                secondary,
                carry,
                allowedOs,
                windowsLicense,
                priority,
                maxWeight,
                minRam,
                ramUpgradeable,
                minStorage,
                minScreen,
                maxScreen,
                must,
                programs,
                questions,
                Source.RULES);
    }

    static List<Question> questions(
            Integer budgetWon,
            Purpose primaryPurpose,
            Carry carry,
            List<OsChoice> allowedOs
    ) {
        List<Question> questions = new ArrayList<>();
        if (budgetWon == null) {
            questions.add(Question.BUDGET);
        }
        if (primaryPurpose == null) {
            questions.add(Question.PURPOSE);
        }
        if (carry == null) {
            questions.add(Question.CARRY);
        }
        if (allowedOs == null || allowedOs.isEmpty()) {
            questions.add(Question.OS);
        }
        return List.copyOf(questions);
    }

    private static Carry interpretCarry(String text) {
        if (HOME_CARRY.matcher(text).find()) {
            return Carry.HOME;
        }
        if (DAILY_CARRY.matcher(text).find()) {
            return Carry.DAILY;
        }
        if (SOMETIMES_CARRY.matcher(text).find()) {
            return Carry.SOMETIMES;
        }
        return null;
    }

    private static List<OsChoice> interpretOs(String text) {
        LinkedHashSet<OsChoice> choices = new LinkedHashSet<>();
        boolean windows = WINDOWS.matcher(text).find();

        if (hasAllowedMac(text)) {
            choices.add(OsChoice.MACOS);
        }
        if (windows) {
            choices.add(OsChoice.WINDOWS_PREINSTALLED);
        }
        if (allowsSelfInstall(text)) {
            choices.add(OsChoice.WINDOWS_SELF_INSTALL);
        }
        return choices.stream()
                .sorted(Comparator.comparingInt(Enum::ordinal))
                .toList();
    }

    static boolean allowsSelfInstall(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        Matcher freedos = FREEDOS.matcher(text);
        while (freedos.find()) {
            if (!SELF_INSTALL_REJECT.matcher(windowAround(
                    text, freedos.start(), freedos.end(), 4, 10)).find()) {
                return true;
            }
        }
        Matcher direct = DIRECT_SELF_INSTALL.matcher(text);
        while (direct.find()) {
            String sentence = sentenceAround(text, direct.start(), direct.end());
            if (OS_CONTEXT.matcher(sentence).find()
                    && !SELF_INSTALL_REJECT.matcher(windowAround(
                            text, direct.start(), direct.end(), 4, 14)).find()) {
                return true;
            }
        }
        Matcher absence = WINDOWS_ABSENCE_ACCEPTED.matcher(text);
        while (absence.find()) {
            if (!WINDOWS_ABSENCE_REJECT.matcher(windowAround(
                    text, absence.start(), absence.end(), 0, 10)).find()) {
                return true;
            }
        }
        return Boolean.TRUE.equals(interpretWindowsLicense(text));
    }

    private static boolean hasAllowedMac(String text) {
        Matcher mac = MAC.matcher(text);
        while (mac.find()) {
            String after = windowAround(text, mac.end(), mac.end(), 0, 12);
            if (!MAC_REJECT.matcher(after).find()) {
                return true;
            }
        }
        return false;
    }

    private static String sentenceAround(String text, int start, int end) {
        int left = start;
        while (left > 0 && !clauseBoundary(text.charAt(left - 1))) {
            left--;
        }
        int right = end;
        while (right < text.length() && !clauseBoundary(text.charAt(right))) {
            right++;
        }
        return text.substring(left, right);
    }

    private static String windowAround(String text, int start, int end, int before, int after) {
        int left = start;
        while (left > 0 && start - (left - 1) <= before && !clauseBoundary(text.charAt(left - 1))) {
            left--;
        }
        int right = end;
        while (right < text.length() && right - end < after && !clauseBoundary(text.charAt(right))) {
            right++;
        }
        return text.substring(left, right);
    }

    private static boolean clauseBoundary(char ch) {
        return ch == '.' || ch == '!' || ch == '?' || ch == '。' || ch == '\n';
    }

    private static Boolean interpretWindowsLicense(String text) {
        if (WINDOWS_LICENSE_NO.matcher(text).find()) {
            return false;
        }
        if (WINDOWS_LICENSE_YES.matcher(text).find()) {
            return true;
        }
        return null;
    }

    private static Priority interpretPriority(String text) {
        // First explicit priority phrase wins when more than one is present.
        List<PriorityMatch> matches = new ArrayList<>();
        addPriorityMatch(PERFORMANCE_PRIORITY, Priority.PERFORMANCE, text, matches);
        addPriorityMatch(PORTABILITY_PRIORITY, Priority.PORTABILITY, text, matches);
        addPriorityMatch(BALANCED_PRIORITY, Priority.BALANCED, text, matches);
        return matches.stream()
                .min(Comparator.comparingInt(PriorityMatch::index))
                .map(PriorityMatch::priority)
                .orElse(null);
    }

    private static void addPriorityMatch(
            Pattern pattern,
            Priority priority,
            String text,
            List<PriorityMatch> matches
    ) {
        Matcher matcher = pattern.matcher(text);
        if (matcher.find()) {
            matches.add(new PriorityMatch(matcher.start(), priority));
        }
    }

    private static boolean mustNear(String text, List<Span> spans) {
        Matcher mustMatcher = MUST.matcher(text);
        while (mustMatcher.find()) {
            int mustStart = mustMatcher.start();
            int mustEnd = mustMatcher.end();
            if (!sameClause(text, mustStart, spans.get(0).start())) {
                continue;
            }
            for (Span span : spans) {
                if (!sameClause(text, mustStart, span.start())) {
                    continue;
                }
                int gap;
                if (mustEnd < span.start()) {
                    gap = span.start() - mustEnd;
                } else if (span.end() < mustStart) {
                    gap = mustStart - span.end();
                } else {
                    gap = 0;
                }
                if (gap <= 18) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean sameClause(String text, int first, int second) {
        int start = Math.min(first, second);
        int end = Math.max(first, second);
        for (int i = start; i < end; i++) {
            char ch = text.charAt(i);
            if (ch == '.' && i > 0 && i + 1 < text.length()
                    && Character.isDigit(text.charAt(i - 1)) && Character.isDigit(text.charAt(i + 1))) {
                continue;
            }
            if (ch == '.' || ch == '!' || ch == '?' || ch == '。' || ch == '\n') {
                return false;
            }
        }
        return true;
    }

    private static List<String> extractPrograms(String lower) {
        record ProgramMatch(int index, String program) {
        }
        List<ProgramMatch> matches = new ArrayList<>();
        for (ProgramKeyword keyword : PROGRAM_KEYWORDS) {
            int index = findKeyword(lower, keyword.keyword());
            if (index >= 0) {
                matches.add(new ProgramMatch(index, keyword.program()));
            }
        }
        LinkedHashMap<String, Integer> firstPerProgram = new LinkedHashMap<>();
        for (ProgramMatch match : matches) {
            firstPerProgram.merge(match.program(), match.index(), Math::min);
        }
        return firstPerProgram.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue()
                        .thenComparing(Map.Entry::getKey))
                .map(Map.Entry::getKey)
                .toList();
    }

    private static int findKeyword(String lowerText, String keyword) {
        String lowerKeyword = keyword.toLowerCase(Locale.ROOT);
        if (lowerKeyword.equals("롤")) {
            return findRegex(lowerText, "(?<![가-힣])롤(?!러|링|백)");
        }
        if (lowerKeyword.equals("워드")) {
            return findRegex(lowerText, "(?<!패스)워드");
        }
        if (lowerKeyword.equals("cad")) {
            return findRegex(lowerText, "(?<![a-z])cad(?![a-z])");
        }
        if (lowerKeyword.equals("lol")) {
            return findRegex(lowerText, "(?<![a-z])lol(?![a-z])");
        }
        if (lowerKeyword.chars().allMatch(ch -> ch < 128 && (Character.isLetterOrDigit(ch) || ch == ' '))) {
            return findRegex(lowerText, "(?<![a-z0-9])" + Pattern.quote(lowerKeyword) + "(?![a-z0-9])");
        }
        return lowerText.indexOf(lowerKeyword);
    }

    private static int findRegex(String text, String regex) {
        Matcher matcher = Pattern.compile(regex).matcher(text);
        return matcher.find() ? matcher.start() : -1;
    }

    private record ProgramKeyword(String program, String keyword) {
    }

    private record PriorityMatch(int index, Priority priority) {
    }

    private record Span(int start, int end) {
    }
}
