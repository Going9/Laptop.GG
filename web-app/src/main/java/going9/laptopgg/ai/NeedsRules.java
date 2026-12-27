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
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class NeedsRules {
    private static final Pattern MUST = Pattern.compile("꼭|무조건|필수|반드시|절대");
    private static final Pattern NEGATED_MUST = Pattern.compile(
            "(?:꼭|무조건|필수|반드시|절대)[^.!?。\\n,;]{0,30}?"
                    + "(?:아니어도|아니라도|아니에요|아니라|아니고|아닐|필요는?\\s*없|필요\\s*없)");
    private static final List<Pattern> LENIENT = List.of(
            Pattern.compile("(?<!불)가능하면"),
            Pattern.compile("(?<!불)가능한"),
            Pattern.compile("되도록"),
            Pattern.compile("웬만하면"),
            Pattern.compile("이왕이면"),
            Pattern.compile("기왕이면"),
            Pattern.compile("선호"),
            Pattern.compile("면\\s*더\\s*좋"),
            Pattern.compile("있으면\\s*(?:더\\s*)?좋"),
            Pattern.compile("작아도"),
            Pattern.compile("없어도"),
            Pattern.compile("상관\\s*없"));
    private static final Pattern APPROXIMATE_AFTER = Pattern.compile("^\\s*(정도|쯤|내외|안팎)");
    private static final Pattern APPROXIMATE_REQUIRED = Pattern.compile(
            "^\\s*(?:은|는|이|가|도)?\\s*(?:돼야|되어야|되야|있어야|까지|이상|이하|초과|미만|부터|필요)");
    private static final List<String> CLAUSE_ENDINGS = List.of("지만", "는데", "은데", "인데", "한데", "고");

    private static final Map<Purpose, List<String>> PURPOSE_KEYWORDS = new LinkedHashMap<>();
    private static final Map<Purpose, List<String>> MAJOR_KEYWORDS = new LinkedHashMap<>();
    private static final Map<Purpose, List<String>> PURPOSE_PATTERNS = new LinkedHashMap<>();
    private static final Set<String> GENERIC_STUDENT_KEYWORDS = Set.of(
            "학생", "대학생", "대학교", "대학", "학교");
    private static final List<KeywordRule> KEYWORD_RULES = new ArrayList<>();
    private static final Set<String> SHORT_KOREAN_KEYWORDS = Set.of(
            "줌", "롤", "일러", "디아", "로아", "마크", "서든", "발로", "스타", "영업");
    private static final String SHORT_KOREAN_SUFFIX =
            "(?=$|\\d|[\\s,.;:!?()\\[\\]~|/]"
                    + "|(?:은|는|이|가|을|를|도|만|과|와|랑|이랑|하고|요|로|으로|에|에서|부터|까지|쯤"
                    + "|해|하|할|함|했|돌|돌려|쓰|써|볼|보|봐|찍|배|용|게임|겜|수업|회의|강의|화상|모임|생각|좋|가능|있|없|직))";

    static {
        PURPOSE_KEYWORDS.put(Purpose.DOCUMENT, List.of(
                "문서", "과제", "인강", "사무", "오피스", "엑셀", "파워포인트", "ppt",
                "워드프로세서", "워드", "한글", "한컴", "대학생", "대학교", "대학", "학생", "학교",
                "강의", "수업", "논문", "숙제", "레포트", "보고서", "업무", "재택근무",
                "넷플릭스", "넷플", "왓챠", "티빙", "화상통화", "화상회의", "줌", "zoom",
                "블로그", "글쓰기", "주식", "차트", "노션", "가계부", "인터넷", "웹서핑",
                "챗gpt", "chatgpt", "챗지피티", "사무용", "회사원", "취준생", "영상통화"));
        PURPOSE_KEYWORDS.put(Purpose.CODING, List.of(
                "개발", "코딩", "프로그래밍", "프로그래머", "파이썬", "python", "자바",
                "java", "자바스크립트", "javascript", "인텔리제이", "intellij", "vscode",
                "vs code", "이클립스", "eclipse", "백엔드", "프론트엔드", "웹개발", "앱개발",
                "알고리즘", "자료구조", "도커", "소프트웨어", "컴퓨터공학", "깃", "git",
                "깃허브", "github", "코틀린", "kotlin", "c언어", "sql", "데이터베이스",
                "안드로이드 스튜디오", "xcode", "유니티", "unity", "언리얼", "unreal",
                "머신러닝", "딥러닝", "spss", "매트랩", "matlab", "r"));
        PURPOSE_KEYWORDS.put(Purpose.PHOTO_DESIGN, List.of(
                "포토샵", "photoshop", "포샵", "일러스트", "일러",
                "illustrator", "피그마", "figma", "이미지 편집", "인디자인",
                "indesign", "라이트룸", "lightroom", "클립스튜디오", "클립 스튜디오",
                "프로크리에이트", "procreate", "사진관", "보정"));
        PURPOSE_KEYWORDS.put(Purpose.VIDEO_EDIT, List.of(
                "프리미어", "premiere", "애펙", "애프터이펙트", "after effects",
                "파이널컷", "final cut", "다빈치", "davinci", "컷편집",
                "브이로그", "릴스", "쇼츠", "캡컷", "트위치", "방송 송출", "송출", "방송"));
        PURPOSE_KEYWORDS.put(Purpose.LIGHT_GAME, List.of(
                "롤", "발로란트", "발로", "valorant", "오버워치", "overwatch", "옵치",
                "리그오브레전드", "league of legends", "lol", "마인크래프트",
                "메이플", "메이플스토리", "피파", "피파온라인", "fc온라인", "fc 온라인",
                "서든", "서든어택", "스타크래프트", "롤체", "마크", "심즈", "로블록스",
                "던파", "던전앤파이터", "리니지", "스타", "테트리스", "문명", "fm",
                "온라인 게임", "캐주얼 게임", "가벼운 게임"));
        PURPOSE_KEYWORDS.put(Purpose.HEAVY_GAME, List.of(
                "스팀", "steam", "배그", "배틀그라운드", "pubg", "사이버펑크",
                "cyberpunk", "고사양 게임", "3a", "aaa", "엘든링", "레드데드",
                "어쌔신 크리드", "어쌔신", "콜오브듀티", "배틀필드", "디아블로", "디아",
                "월드오브워크래프트", "로스트아크", "로아", "몬스터헌터", "몬헌",
                "검은사막", "스팀게임", "스팀 대작", "gta", "아이온2", "아이온",
                "팰월드", "스텔라블레이드", "스텔라 블레이드", "와우", "원신", "시티즈"));
        PURPOSE_KEYWORDS.put(Purpose.CAD_3D, List.of(
                "캐드", "cad", "오토캐드", "autocad", "블렌더", "blender", "3d", "3디",
                "모델링", "스케치업", "sketchup", "지브러시", "zbrush", "루미온",
                "렌더링", "설계", "솔리드웍스", "솔웍", "카티아", "catia", "인벤터",
                "레빗", "revit", "3ds max", "3ds", "퓨전360", "퓨전 360", "라이노", "rhino"));

        MAJOR_KEYWORDS.put(Purpose.CAD_3D, List.of(
                "건축", "건축과", "건축학", "건축공학", "기계과", "기계공학", "기계설계",
                "기계 전공", "인테리어", "인테리어디자인", "인테리어 디자인", "인테리어 디자이너", "인테리어디자이너", "토목", "토목공학", "산업디자인",
                "제품디자인", "금형", "자동차과", "항공공학", "조선공학", "모델러"));
        MAJOR_KEYWORDS.put(Purpose.CODING, List.of(
                "컴공", "컴퓨터공학", "컴퓨터학", "컴퓨터과", "컴퓨터과학", "소프트웨어과",
                "소프트웨어학과", "소프트웨어공학", "개발자", "프로그래머", "앱개발자",
                "웹개발자", "데이터 분석가", "데이터분석", "데이터 사이언스", "데이터과학",
                "전산과", "정보통신", "전자과", "전기과", "전자공학", "전기공학", "화학공학"));
        MAJOR_KEYWORDS.put(Purpose.PHOTO_DESIGN, List.of(
                "웹툰", "시각디자인", "만화가", "만화", "사진작가", "사진과", "사진학",
                "그래픽 디자이너", "그래픽디자이너", "디자이너", "일러스트레이터", "편집디자인",
                "미대"));
        MAJOR_KEYWORDS.put(Purpose.VIDEO_EDIT, List.of(
                "영상과", "영상학", "영화과", "유튜버", "편집자", "영상 편집자", "크리에이터",
                "촬영감독"));
        MAJOR_KEYWORDS.put(Purpose.DOCUMENT, List.of(
                "의대", "의학과", "의예과", "간호과", "간호학과", "간호대", "간호사",
                "법대", "법학과", "법학", "로스쿨", "변호사", "경영학과", "경영학", "경영",
                "번역가", "번역학", "번역", "통역", "경리", "회계", "세무", "공무원",
                "공직", "교사", "선생님", "교수", "강사", "사무직", "비서", "행정직",
                "행정", "마케팅", "영업", "약대", "치대", "수의대", "사서", "은행원"));

        PURPOSE_PATTERNS.put(Purpose.DOCUMENT, List.of(
                "(?:유튜브|youtube)(?![^.!?。\\n]{0,12}(?:편집|찍|촬영|올리|제작|크리에이터|채널))",
                "(?:영상|동영상)\\s*(?:시청|보는|보기|볼|봄|봐|강의|강좌|수업)",
                "사진[^.!?。\\n]{0,8}(?:저장|보관|정리|모으|백업)"));
        PURPOSE_PATTERNS.put(Purpose.VIDEO_EDIT, List.of(
                "(?:유튜브|youtube)[^.!?。\\n]{0,12}(?:편집|찍|촬영|올리|제작|크리에이터)",
                "(?:영상|동영상)\\s*(?:편집|제작|만들|촬영|올리|업로드|크리에이터)",
                "(?:릴스|쇼츠|브이로그)[^.!?。\\n]{0,10}(?:만들|편집|제작|찍|올리|촬영)"));
        PURPOSE_PATTERNS.put(Purpose.PHOTO_DESIGN, List.of(
                "디자인(?:\\s*(?:작업|해요|해|합니다|함|일|업무|공부|수업|전공|과|학과|용|프로그램|직무|일해|쪽|하는|하시|배우|툴))",
                "시각\\s*디자인",
                "그래픽\\s*(?:작업|디자인|디자이너|편집|툴|프로그램|공부|수업|전공|과|용|해요|해|일)",
                "사진\\s*(?:보정|편집|작업|찍|촬영|리터칭|수정)",
                "그림\\s*(?:그려|그리|그리는|그릴|그림|작업|공부)"));
        PURPOSE_PATTERNS.put(Purpose.CODING, List.of(
                "(?<![a-z])ai(?![a-z])\\s*(?:개발|전공|공부|프로그래밍|코딩|모델|엔지니어|연구|학과|과|직무|분야|관련|서비스|만들|배우)",
                "인공지능\\s*(?:개발|전공|공부|프로그래밍|코딩|모델|엔지니어|연구|학과|과|직무|분야|관련|서비스)"));
        PURPOSE_PATTERNS.put(Purpose.HEAVY_GAME, List.of(
                "3(?:d|디)\\s*게임"));

        for (Map.Entry<Purpose, List<String>> entry : PURPOSE_KEYWORDS.entrySet()) {
            for (String keyword : entry.getValue()) {
                addKeywordRule(entry.getKey(), keyword, false, KEYWORD_RULES);
            }
        }
        for (Map.Entry<Purpose, List<String>> entry : MAJOR_KEYWORDS.entrySet()) {
            for (String keyword : entry.getValue()) {
                addKeywordRule(entry.getKey(), keyword, true, KEYWORD_RULES);
            }
        }
        for (Map.Entry<Purpose, List<String>> entry : PURPOSE_PATTERNS.entrySet()) {
            for (String regex : entry.getValue()) {
                KEYWORD_RULES.add(new KeywordRule(entry.getKey(), null,
                        Pattern.compile(regex, Pattern.CASE_INSENSITIVE), false, false));
            }
        }
    }

    private static final Pattern HOME_CARRY = Pattern.compile(
            "집에서만|집에서\\s*주로|주로\\s*집에서|재택|이동\\s*없이|외부\\s*이동\\s*없이|거의\\s*집에서"
                    + "|책상에(?:만|는|도)?\\s*(?:고정|두|둘|놓)|고정해서|고정용"
                    + "|휴대\\s*(?:[를는은도]\\s*)?(?:안\\s*(?:하|해|함)|하지\\s*않|불필요)"
                    + "|(?:들고|가지고)\\s*(?:다니지\\s*않|안\\s*다니)"
                    + "|집에\\s*(?:두고|둘|놓고|놓을)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern DAILY_CARRY = Pattern.compile(
            "통학|출퇴근|등교|출근|왔다\\s*갔다"
                    + "|매일\\s*[^.!?。\\n]{0,12}(?:이동|들고|가지고|가져|휴대|가방|다니|다녀|다님|등교|통학|출퇴근)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern SOMETIMES_CARRY = Pattern.compile(
            "가끔[^.!?。\\n]{0,25}(?:들고|가지고|가져|이동|휴대|외출|출장|여행|가방|다니|다녀|다님|등교|통학|나가|외부|카페|도서관|야외)"
                    + "|(?:들고|가지고|가져|이동|휴대|외출|출장|여행|가방|다니|다녀|다님|등교|통학|나가|외부|카페|도서관|야외)"
                    + "[^.!?。\\n]{0,25}가끔"
                    + "|(?:주말|주말에만|주말마다)[^.!?。\\n]{0,20}(?:들고|가지고|가져|이동|휴대|외출|여행|가방|다니|다녀|나가|카페|도서관|야외)"
                    + "|출장"
                    + "|(?:한\\s*달|1\\s*달|한달|일주일|1\\s*주|매달|매주|한\\s*주)"
                    + "[^.!?。\\n]{0,12}(?:한|두|두어|두세|서너|몇|1|2|3|4)\\s*번"
                    + "|(?:두어|한두|두세|서너)\\s*번"
                    + "[^.!?。\\n]{0,15}(?:들고|가지고|이동|휴대|외출|출장|여행|가방|다니|나가|카페|도서관|야외)",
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
            "^\\s*(?:은|는|이|가|도)?\\s*(?:말고|빼고|제외|싫"
                    + "|안\\s*(?:쓰|쓸|써|사용|원|원해|할|해)|못\\s*(?:쓰|사용)|필요\\s*없)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern MAC_DO = Pattern.compile(
            "^\\s*도(?=$|[\\s,./!?]|는|가|이|요|만|또|역시)",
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
    private static final Pattern DO_PARTICLE = Pattern.compile(
            "^\\s*(?:[가-힣]{1,4})?도(?=$|[\\s,.;!?]|해|하|쓰|돌|보|할|했|함|돼|되|좋|가능|배|써)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern NEGATED_ACTIVITY = Pattern.compile(
            "^\\s*(?:(?:편집|작업|공부|사용|활동|게임|용도|전공|스터디|일|보정|모델링)\\s*)?"
                    + "(?:은|는|이|가|도|을|를|만|에는|에서|으로|로|와|과|랑|이랑)?\\s*(?:"
                    + "(?:안|못)\\s*(?:하|해|함|하고|하지|할|돌|쓰|씀|써|사용|봄|보|볼|봐|찍|켜|돌리|배우|됨|되|나|쓸|누|씁|작업|편집|설치|합|한|싶|원|좋|필요)"
                    + "|필요\\s*없|말고|빼고|제외|싫|하지\\s*않|안\\s*함|안\\s*해|못\\s*씀|안\\s*씀|안\\s*돌|못\\s*쓰|못\\s*하)",
            Pattern.CASE_INSENSITIVE);

    private NeedsRules() {
    }

    static InterpretedNeeds interpret(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        TextFacts.BudgetHit budgetHit = TextFacts.findBudget(text);
        Integer budget = budgetHit == null ? null : budgetHit.value();

        List<Purpose> purposes = purposeOrder(text, collectPurposeHits(text, lower));
        Purpose primary = purposes.isEmpty() ? null : purposes.get(0);
        List<Purpose> secondary = purposes.stream()
                .skip(1)
                .filter(purpose -> purpose != primary)
                .toList();

        Carry carry = interpretCarry(text);
        List<OsChoice> allowedOs = interpretOs(text);
        Boolean windowsLicense = interpretWindowsLicense(text);
        Priority priority = interpretPriority(text);

        List<TextFacts.WeightHit> allWeightHits = TextFacts.findWeight(text);
        List<TextFacts.WeightHit> weightHits = allWeightHits.stream()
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
        if (maxWeight != null) {
            TextFacts.WeightHit chosenWeight = weightHits.get(weightHits.size() - 1);
            List<Span> allWeightSpans = allWeightHits.stream()
                    .map(hit -> new Span(hit.start(), hit.end())).toList();
            List<Span> chosenWeightSpans = allWeightHits.stream()
                    .filter(hit -> Double.compare(hit.value(), chosenWeight.value()) == 0)
                    .map(hit -> new Span(hit.start(), hit.end())).toList();
            if (defaultMust(text, allWeightSpans, chosenWeightSpans, differentWeights(allWeightHits))) {
                must.add("weight");
            }
        }
        if (minRam != null) {
            TextFacts.NumberHit chosenRam = ramHits.get(0);
            if (defaultMust(text, numberSpans(ramHits),
                    numberSpans(ramHits.stream().filter(hit -> hit.value() == chosenRam.value()).toList()),
                    differentNumbers(ramHits))) {
                must.add("ram");
            }
        }
        if (ramUpgradeable != null && mustNear(text, List.of(new Span(
                upgradeHit.start(), upgradeHit.end())))) {
            must.add("ramUpgrade");
        }
        if (minStorage != null) {
            TextFacts.NumberHit chosenStorage = storageHits.get(0);
            if (defaultMust(text, numberSpans(storageHits),
                    numberSpans(storageHits.stream().filter(hit -> hit.value() == chosenStorage.value()).toList()),
                    differentNumbers(storageHits))) {
                must.add("storage");
            }
        }
        if ((minScreen != null || maxScreen != null) && !screen.hits().isEmpty()) {
            List<Span> allScreenSpans = screen.hits().stream()
                    .map(hit -> new Span(hit.start(), hit.end())).toList();
            List<Span> chosenScreenSpans = screen.hits().stream()
                    .filter(hit -> (minScreen != null && minScreen.equals(hit.min()))
                            || (maxScreen != null && maxScreen.equals(hit.max())))
                    .map(hit -> new Span(hit.start(), hit.end())).toList();
            if (defaultMust(text, allScreenSpans, chosenScreenSpans, differentScreens(screen.hits()))) {
                must.add("screen");
            }
        }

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
        if (DAILY_CARRY.matcher(text).find()) {
            return Carry.DAILY;
        }
        if (SOMETIMES_CARRY.matcher(text).find()) {
            return Carry.SOMETIMES;
        }
        if (HOME_CARRY.matcher(text).find()) {
            return Carry.HOME;
        }
        return null;
    }

    private static List<OsChoice> interpretOs(String text) {
        LinkedHashSet<OsChoice> choices = new LinkedHashSet<>();
        boolean windowsMentioned = WINDOWS.matcher(text).find();
        boolean windows = hasAllowedWindows(text);
        boolean windowsRejected = windowsMentioned && !windows;
        boolean mac = hasAllowedMac(text);
        boolean macDo = hasAllowedMacDo(text) && !windowsRejected;

        if (mac) {
            choices.add(OsChoice.MACOS);
        }
        if (windows || macDo) {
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
        return hasUnrejected(text, MAC);
    }

    private static boolean hasAllowedMacDo(String text) {
        Matcher matcher = MAC.matcher(text);
        while (matcher.find()) {
            String after = windowAround(text, matcher.end(), matcher.end(), 0, 12);
            if (!MAC_REJECT.matcher(after).find() && MAC_DO.matcher(after).find()) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasAllowedWindows(String text) {
        return hasUnrejected(text, WINDOWS);
    }

    private static boolean hasUnrejected(String text, Pattern pattern) {
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            String after = windowAround(text, matcher.end(), matcher.end(), 0, 12);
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

    private static boolean defaultMust(
            String text,
            List<Span> allSpans,
            List<Span> chosenSpans,
            boolean ambiguous
    ) {
        if (hasMatchInClause(text, NEGATED_MUST, chosenSpans)) {
            return false;
        }
        if (ambiguous) {
            return hasAttachedMust(text, chosenSpans, allSpans);
        }
        if (hasMatchInClause(text, MUST, chosenSpans)) {
            return true;
        }
        return !hasLenient(text, chosenSpans);
    }

    private static boolean hasAttachedMust(String text, List<Span> chosenSpans, List<Span> allSpans) {
        Matcher mustMatcher = MUST.matcher(text);
        while (mustMatcher.find()) {
            int mustStart = mustMatcher.start();
            int mustEnd = mustMatcher.end();
            int bestGap = Integer.MAX_VALUE;
            for (Span span : allSpans) {
                if (sameClause(text, mustStart, span.start())) {
                    bestGap = Math.min(bestGap, mustGap(text, mustStart, mustEnd, span));
                }
            }
            if (bestGap > 18) {
                continue;
            }
            for (Span chosen : chosenSpans) {
                if (sameClause(text, mustStart, chosen.start())
                        && mustGap(text, mustStart, mustEnd, chosen) == bestGap) {
                    return true;
                }
            }
        }
        return false;
    }

    private static int mustGap(String text, int mustStart, int mustEnd, Span span) {
        if (mustEnd < span.start()) {
            return span.start() - mustEnd;
        }
        if (span.end() < mustStart) {
            return mustStart - span.end();
        }
        return 0;
    }

    private static List<Span> numberSpans(List<TextFacts.NumberHit> hits) {
        return hits.stream().map(hit -> new Span(hit.start(), hit.end())).toList();
    }

    private static boolean differentNumbers(List<TextFacts.NumberHit> hits) {
        if (hits.size() < 2) {
            return false;
        }
        int first = hits.get(0).value();
        for (TextFacts.NumberHit hit : hits) {
            if (hit.value() != first) {
                return true;
            }
        }
        return false;
    }

    private static boolean differentWeights(List<TextFacts.WeightHit> hits) {
        if (hits.size() < 2) {
            return false;
        }
        double first = hits.get(0).value();
        for (TextFacts.WeightHit hit : hits) {
            if (Double.compare(hit.value(), first) != 0) {
                return true;
            }
        }
        return false;
    }

    private static boolean differentScreens(List<TextFacts.ScreenHit> hits) {
        if (hits.size() < 2) {
            return false;
        }
        TextFacts.ScreenHit first = hits.get(0);
        for (TextFacts.ScreenHit hit : hits) {
            if (!Objects.equals(hit.min(), first.min()) || !Objects.equals(hit.max(), first.max())) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasLenient(String text, List<Span> spans) {
        for (Span span : spans) {
            if (approximately(text, span.end())) {
                return true;
            }
        }
        for (Pattern pattern : LENIENT) {
            if (hasMatchInClause(text, pattern, spans)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasMatchInClause(String text, Pattern pattern, List<Span> spans) {
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            for (Span span : spans) {
                if (sameClause(text, matcher.start(), span.start())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean approximately(String text, int end) {
        String after = text.substring(end);
        Matcher marker = APPROXIMATE_AFTER.matcher(after);
        if (!marker.find()) {
            return false;
        }
        return !APPROXIMATE_REQUIRED.matcher(after.substring(marker.end())).find();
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
            if (ch == '.' || ch == '!' || ch == '?' || ch == '。' || ch == '\n'
                    || ch == ',' || ch == '，' || ch == ';' || ch == '；') {
                return false;
            }
        }
        for (int i = start; i < end; i++) {
            if (endsClauseAt(text, i)) {
                return false;
            }
        }
        return true;
    }

    private static boolean endsClauseAt(String text, int index) {
        if (index < 0 || index >= text.length()) {
            return false;
        }
        if (index + 1 < text.length()) {
            char next = text.charAt(index + 1);
            if (!Character.isWhitespace(next) && ",.!?。，；;:()[]{}".indexOf(next) < 0) {
                return false;
            }
        }
        for (String ending : CLAUSE_ENDINGS) {
            int start = index - ending.length() + 1;
            if (start >= 0 && text.startsWith(ending, start)) {
                return true;
            }
        }
        return false;
    }

    private static void addKeywordRule(
            Purpose purpose,
            String rawKeyword,
            boolean major,
            List<KeywordRule> target
    ) {
        String keyword = rawKeyword.toLowerCase(Locale.ROOT);
        boolean generic = !major && GENERIC_STUDENT_KEYWORDS.contains(keyword);
        if (SHORT_KOREAN_KEYWORDS.contains(keyword)) {
            target.add(new KeywordRule(purpose, null,
                    Pattern.compile("(?<![가-힣])" + Pattern.quote(keyword) + SHORT_KOREAN_SUFFIX),
                    major, generic));
        } else if (keyword.equals("워드")) {
            target.add(new KeywordRule(purpose, null,
                    Pattern.compile("(?<!패스)워드"), major, generic));
        } else if (keyword.equals("cad")) {
            target.add(new KeywordRule(purpose, null,
                    Pattern.compile("(?<![a-z])cad(?![a-z])", Pattern.CASE_INSENSITIVE), major, generic));
        } else if (keyword.equals("lol")) {
            target.add(new KeywordRule(purpose, null,
                    Pattern.compile("(?<![a-z])lol(?![a-z])", Pattern.CASE_INSENSITIVE), major, generic));
        } else if (keyword.chars().allMatch(ch -> ch < 128 && (Character.isLetterOrDigit(ch) || ch == ' '))) {
            target.add(new KeywordRule(purpose, null,
                    Pattern.compile("(?<![a-z0-9])" + Pattern.quote(keyword) + "(?![a-z0-9])",
                            Pattern.CASE_INSENSITIVE), major, generic));
        } else {
            target.add(new KeywordRule(purpose, keyword, null, major, generic));
        }
    }

    private static List<PurposeHit> collectPurposeHits(String text, String lower) {
        List<PurposeHit> raw = new ArrayList<>();
        for (KeywordRule rule : KEYWORD_RULES) {
            rule.collect(text, lower, raw);
        }
        raw.sort(Comparator.comparingInt(PurposeHit::start).thenComparingInt(PurposeHit::end));
        List<PurposeHit> hits = new ArrayList<>();
        List<PurposeHit> negated = new ArrayList<>();
        for (PurposeHit hit : raw) {
            if (isNegated(text, hit.end())) {
                negated.add(hit);
            } else {
                hits.add(hit);
            }
        }
        hits.removeIf(hit -> negated.stream().anyMatch(other -> other.purpose() == hit.purpose()
                && other.start() <= hit.start() && other.end() >= hit.end()));
        hits.removeIf(hit -> hits.stream().anyMatch(other -> other.purpose() != hit.purpose()
                && other.start() <= hit.start() && other.end() >= hit.end()
                && other.end() - other.start() > hit.end() - hit.start()));
        hits.removeIf(hit -> hits.stream().anyMatch(other -> other.purpose() == hit.purpose()
                && other.start() <= hit.start() && other.end() >= hit.end()
                && other.end() - other.start() > hit.end() - hit.start()));
        return hits;
    }

    private static boolean isNegated(String text, int from) {
        int end = Math.min(text.length(), from + 32);
        return end > from && NEGATED_ACTIVITY.matcher(text.substring(from, end)).find();
    }

    private static List<Purpose> purposeOrder(String text, List<PurposeHit> hits) {
        if (hits.isEmpty()) {
            return List.of();
        }
        boolean hasMajor = hits.stream().anyMatch(PurposeHit::major);
        if (!hasMajor) {
            return withPrimaryOverride(new ArrayList<>(orderedPurposes(minStart(hits))));
        }
        List<PurposeHit> active = hits.stream().filter(hit -> !hit.generic()).toList();
        if (active.isEmpty()) {
            active = hits;
        }
        List<PurposeHit> direct = active.stream().filter(hit -> !hit.major()).toList();
        List<PurposeHit> major = active.stream().filter(PurposeHit::major).toList();
        if (direct.isEmpty()) {
            return withPrimaryOverride(new ArrayList<>(orderedPurposes(minStart(major))));
        }
        boolean allDirectDo = direct.stream().allMatch(hit -> hasDoParticle(text, hit.end()));
        if (allDirectDo) {
            List<Purpose> purposes = new ArrayList<>();
            for (Map.Entry<Purpose, Integer> entry : orderedEntries(minStart(major))) {
                purposes.add(entry.getKey());
            }
            for (Map.Entry<Purpose, Integer> entry : orderedEntries(minStart(direct))) {
                if (!purposes.contains(entry.getKey())) {
                    purposes.add(entry.getKey());
                }
            }
            return purposes;
        }
        return withPrimaryOverride(new ArrayList<>(orderedPurposes(minStart(direct))));
    }

    private static boolean hasDoParticle(String text, int end) {
        int limit = Math.min(text.length(), end + 12);
        return end < limit && DO_PARTICLE.matcher(text.substring(end, limit)).find();
    }

    private static List<Purpose> withPrimaryOverride(List<Purpose> purposes) {
        applyPrimaryOverride(purposes);
        return purposes;
    }

    private static Map<Purpose, Integer> minStart(List<PurposeHit> hits) {
        LinkedHashMap<Purpose, Integer> first = new LinkedHashMap<>();
        for (PurposeHit hit : hits) {
            first.merge(hit.purpose(), hit.start(), Math::min);
        }
        return first;
    }

    private static List<Purpose> orderedPurposes(Map<Purpose, Integer> first) {
        return orderedEntries(first).stream().map(Map.Entry::getKey).toList();
    }

    private static List<Map.Entry<Purpose, Integer>> orderedEntries(Map<Purpose, Integer> first) {
        List<Map.Entry<Purpose, Integer>> entries = new ArrayList<>(first.entrySet());
        entries.sort(Comparator.comparingInt((Map.Entry<Purpose, Integer> entry) -> entry.getValue())
                .thenComparingInt(entry -> entry.getKey().ordinal()));
        return entries;
    }

    private static void applyPrimaryOverride(List<Purpose> purposes) {
        if (purposes.contains(Purpose.HEAVY_GAME) && purposes.contains(Purpose.LIGHT_GAME)) {
            moveToFront(purposes, Purpose.HEAVY_GAME);
        }
        if (purposes.contains(Purpose.CODING) && purposes.contains(Purpose.DOCUMENT)) {
            moveToFront(purposes, Purpose.CODING);
        }
    }

    private static void moveToFront(List<Purpose> purposes, Purpose purpose) {
        if (purposes instanceof ArrayList<Purpose> list && list.remove(purpose)) {
            list.add(0, purpose);
        }
    }

    private record KeywordRule(Purpose purpose, String literal, Pattern pattern, boolean major, boolean generic) {
        void collect(String text, String lower, List<PurposeHit> hits) {
            if (literal != null) {
                int from = 0;
                while (from <= lower.length()) {
                    int index = lower.indexOf(literal, from);
                    if (index < 0) {
                        break;
                    }
                    hits.add(new PurposeHit(purpose, index, index + literal.length(), major, generic));
                    from = index + Math.max(1, literal.length());
                }
                return;
            }
            Matcher matcher = pattern.matcher(text);
            while (matcher.find()) {
                hits.add(new PurposeHit(purpose, matcher.start(), matcher.end(), major, generic));
            }
        }
    }

    private record PurposeHit(Purpose purpose, int start, int end, boolean major, boolean generic) {
    }

    private record PriorityMatch(int index, Priority priority) {
    }

    private record Span(int start, int end) {
    }
}
