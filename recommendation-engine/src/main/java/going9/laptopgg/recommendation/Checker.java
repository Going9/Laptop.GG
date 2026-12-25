package going9.laptopgg.recommendation;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

final class Checker {
    private Checker() {
    }

    static PurchaseCheck check(
            BuyerNeeds needs,
            LaptopOffer target,
            List<LaptopOffer> catalog,
            Instant now,
            EnginePolicy policy
    ) {
        Objects.requireNonNull(target, "target");
        Assessor.Profile profile = Assessor.profile(target);
        Assessment assessment = profile.assessment();
        Fit primaryFit = assessment.fits().getOrDefault(needs.primaryPurpose(), Fit.UNKNOWN);
        List<Purpose> secondary = needs.secondaryPurposes().stream()
                .sorted(Comparator.comparingInt(Enum::ordinal)).toList();
        boolean secondaryUnknown = false;
        boolean secondaryInsufficient = false;
        for (Purpose purpose : secondary) {
            Fit fit = assessment.fits().getOrDefault(purpose, Fit.UNKNOWN);
            if (fit == Fit.UNKNOWN) {
                secondaryUnknown = true;
            } else if (fit == Fit.INSUFFICIENT) {
                secondaryInsufficient = true;
            }
        }
        boolean pricePresent = target.priceWon() != null && target.priceWon() > 0;
        List<Requirements.FieldCheck> requiredChecks = Requirements.check(needs.required(), target);
        boolean requiredUnknown = requiredChecks.stream().anyMatch(c -> !c.satisfied() && c.unknown());
        boolean requiredViolated = requiredChecks.stream().anyMatch(c -> !c.satisfied() && !c.unknown());
        boolean specIssue = !assessment.specIssues().isEmpty();
        boolean insufficient = !pricePresent || primaryFit == Fit.UNKNOWN || secondaryUnknown
                || requiredUnknown || specIssue;

        Candidate targetCandidate = pricePresent
                ? Evaluator.toCandidate(needs, target, profile, policy) : null;
        boolean windowsCostUnknown = targetCandidate != null && targetCandidate.windowsCostUnknown();
        Map<String, Note> unknownMap = UnknownNotes.collectCheckUnknowns(
                needs, target, profile, !pricePresent, windowsCostUnknown);

        boolean osOk = OsKind.accepts(profile.os(), needs.allowedOs());
        boolean windowsPurchaseNeeded = profile.os() == OsKind.NONE && !needs.hasWindowsLicense();

        List<Note> passed = new ArrayList<>();
        List<Note> warnings = new ArrayList<>();
        for (Requirements.FieldCheck fieldCheck : requiredChecks) {
            if (fieldCheck.satisfied()) {
                passed.add(requiredPassed(fieldCheck));
            } else if (!fieldCheck.unknown()) {
                warnings.add(requiredWarning(fieldCheck));
            }
        }
        if (osOk) {
            passed.add(new Note("OS_OK", "허용한 운영체제 조건에 맞아요."));
        } else {
            warnings.add(new Note("OS_MISMATCH", "허용한 운영체제 조건에 맞지 않아요."));
        }
        if (pricePresent && targetCandidate.totalCostWon() <= needs.budgetWon()) {
            String text = targetCandidate.windowsCostUnknown()
                    ? "확인된 비용 기준으로는 예산 이내예요." : "총구매 비용이 예산 이내예요.";
            passed.add(new Note("BUDGET_OK", text));
        } else if (pricePresent) {
            warnings.add(new Note("OVER_BUDGET", "총구매 비용이 예산을 넘어요."));
        }
        if (primaryFit == Fit.SUFFICIENT) {
            passed.add(new Note("PRIMARY_FIT_SUFFICIENT",
                    NoteText.primarySufficient(needs.primaryPurpose())));
        } else if (primaryFit == Fit.POSSIBLE) {
            warnings.add(new Note("PRIMARY_FIT_POSSIBLE",
                    NoteText.primaryPossibleCaution(needs.primaryPurpose())));
        } else if (primaryFit == Fit.INSUFFICIENT) {
            warnings.add(new Note("PRIMARY_FIT_INSUFFICIENT",
                    NoteText.primaryInsufficientCaution(needs.primaryPurpose())));
        }
        if (windowsPurchaseNeeded) {
            warnings.add(new Note("WINDOWS_PURCHASE_REQUIRED", "윈도우를 별도로 구매해 설치해야 해요."));
        }
        if (targetCandidate != null) {
            for (Preferences.Item item : targetCandidate.preferences()) {
                if (!item.satisfied() && item.actual() != null) {
                    Note warning = NoteFactory.preferenceWarning(item);
                    if (warning != null) {
                        warnings.add(warning);
                    }
                }
            }
        }
        for (Purpose purpose : secondary) {
            Fit fit = assessment.fits().getOrDefault(purpose, Fit.UNKNOWN);
            if (fit == Fit.INSUFFICIENT) {
                warnings.add(new Note("SECONDARY_FIT_INSUFFICIENT", "부가 용도인 "
                        + NoteText.purposeLabel(purpose) + "에는 성능이 부족해요."));
            }
        }
        if (profile.snapdragon()) {
            warnings.add(new Note("SNAPDRAGON_COMPAT",
                    "일부 보안 프로그램·프린터·게임이 동작하지 않을 수 있어 쓰는 프로그램을 먼저 확인하세요."));
        }
        if (profile.mac()) {
            warnings.add(new Note("MAC_COMPAT", "윈도우 전용 프로그램은 바로 쓸 수 없어요."));
        }
        for (String issue : assessment.specIssues()) {
            warnings.add(new Note("SPEC_ISSUE", issue));
        }

        boolean registered = target.id() > 0;
        boolean statusBlocked = registered && target.offerStatus() != OfferStatus.AVAILABLE;
        boolean stalePrice = registered && pricePresent && !Evaluator.isPriceFresh(target, now, policy);
        boolean optionUnverified = registered && !AffiliateLinks.identifiesOption(target.sourceProductUrl());
        boolean linkUnverified = registered
                && (!target.active() || !AffiliateLinks.isPartnerLink(target.affiliateUrl()));
        if (statusBlocked) {
            warnings.add(new Note("OFFER_STATUS", statusReason(target.offerStatus())));
        }
        if (stalePrice) {
            warnings.add(new Note("PRICE_STALE", "가격을 확인한 지 "
                    + policy.priceMaxAge().toHours() + "시간이 넘었어요."));
        }
        if (optionUnverified) {
            warnings.add(new Note("OPTION_UNVERIFIED", "판매 옵션을 특정할 수 없어요."));
        }
        if (linkUnverified) {
            warnings.add(new Note("LINK_UNVERIFIED", "판매 링크를 확인할 수 없어요."));
        }

        Optional<Candidate> better = Optional.empty();
        if (!insufficient && pricePresent
                && (primaryFit == Fit.POSSIBLE || primaryFit == Fit.SUFFICIENT)) {
            better = findBetterOption(needs, target, targetCandidate, catalog, now, policy);
        }

        PurchaseCheck.Verdict verdict;
        if (insufficient) {
            verdict = PurchaseCheck.Verdict.INSUFFICIENT_INFO;
        } else if (requiredViolated || !osOk
                || targetCandidate.totalCostWon() > needs.budgetWon()
                || primaryFit == Fit.INSUFFICIENT
                || secondaryInsufficient) {
            verdict = PurchaseCheck.Verdict.OTHER_OPTION;
        } else if (better.isPresent()) {
            verdict = PurchaseCheck.Verdict.OTHER_OPTION;
        } else if (primaryFit == Fit.POSSIBLE || targetCandidate.mismatches() > 0 || windowsPurchaseNeeded) {
            verdict = PurchaseCheck.Verdict.CONDITIONAL;
        } else {
            verdict = PurchaseCheck.Verdict.BUY;
        }
        if (statusBlocked) {
            verdict = PurchaseCheck.Verdict.OTHER_OPTION;
        } else if ((stalePrice || optionUnverified || linkUnverified)
                && verdict == PurchaseCheck.Verdict.BUY) {
            verdict = PurchaseCheck.Verdict.CONDITIONAL;
        }

        Optional<Pick> evaluated = targetCandidate == null
                ? Optional.empty()
                : Optional.of(NoteFactory.createPick(needs, targetCandidate, List.of()));
        List<Note> unknowns = List.copyOf(unknownMap.values());
        List<String> questions = unknowns.stream()
                .map(note -> UnknownNotes.sellerQuestion(note.code()))
                .toList();
        boolean purchasable = target.id() > 0 && Evaluator.eligible(target, now, policy, profile);
        return new PurchaseCheck(
                verdict,
                evaluated,
                passed,
                warnings,
                unknowns,
                questions,
                better.map(Candidate::offer),
                purchasable);
    }

    private static String statusReason(OfferStatus status) {
        return switch (status) {
            case SOLD_OUT -> "품절된 상품이에요.";
            case MISMATCH -> "판매 옵션이 상품 정보와 일치하지 않아요.";
            case HELD -> "판매 정보를 확인하는 중이에요.";
            case AVAILABLE -> "판매 가능한 상태가 아니에요.";
        };
    }

    private static Optional<Candidate> findBetterOption(
            BuyerNeeds needs,
            LaptopOffer target,
            Candidate targetCandidate,
            List<LaptopOffer> catalog,
            Instant now,
            EnginePolicy policy
    ) {
        Evaluator.Outcome outcome = Evaluator.evaluate(needs, catalog, now, policy);
        Candidate best = null;
        for (Candidate candidate : outcome.candidates()) {
            boolean sameTarget = candidate.offer().id() == target.id()
                    && (target.id() != 0 || candidate.offer().equals(target));
            if (sameTarget) {
                continue;
            }
            if (!Evaluator.fitsNoWorse(needs, targetCandidate, candidate)) {
                continue;
            }
            long difference = targetCandidate.totalCostWon() - candidate.totalCostWon();
            if (difference <= 0 || difference * 10 < targetCandidate.totalCostWon()) {
                continue;
            }
            if (best == null || Evaluator.PICK_ORDER.compare(candidate, best) < 0) {
                best = candidate;
            }
        }
        return Optional.ofNullable(best);
    }

    private static Note requiredPassed(Requirements.FieldCheck check) {
        return switch (check.field()) {
            case "maxWeightKg" -> new Note("REQUIRED_WEIGHT_PASSED", "무게가 " + check.actual()
                    + "으로 필수 조건 " + check.expected() + " 이하를 만족해요.");
            case "minRamGb" -> new Note("REQUIRED_RAM_PASSED", "RAM이 " + check.actual()
                    + "로 필수 조건 " + check.expected() + " 이상을 만족해요.");
            case "ramUpgradeable" -> new Note("REQUIRED_RAM_UPGRADE_PASSED",
                    "RAM 증설 가능 여부가 필수 조건과 일치해요.");
            case "minStorageGb" -> new Note("REQUIRED_STORAGE_PASSED", "저장 공간이 " + check.actual()
                    + "로 필수 조건 " + check.expected() + " 이상을 만족해요.");
            case "minScreenInch" -> new Note("REQUIRED_SCREEN_MIN_PASSED", "화면 크기가 " + check.actual()
                    + "으로 필수 조건 " + check.expected() + " 이상을 만족해요.");
            case "maxScreenInch" -> new Note("REQUIRED_SCREEN_MAX_PASSED", "화면 크기가 " + check.actual()
                    + "으로 필수 조건 " + check.expected() + " 이하를 만족해요.");
            default -> new Note("REQUIRED_PASSED", "필수 조건을 만족해요.");
        };
    }

    private static Note requiredWarning(Requirements.FieldCheck check) {
        return switch (check.field()) {
            case "maxWeightKg" -> new Note("REQUIRED_WEIGHT_FAILED", "무게가 " + check.actual()
                    + "으로 필수 조건 " + check.expected() + "을 넘어요.");
            case "minRamGb" -> new Note("REQUIRED_RAM_FAILED", "RAM이 " + check.actual()
                    + "로 필수 조건 " + check.expected() + "보다 적어요.");
            case "ramUpgradeable" -> new Note("REQUIRED_RAM_UPGRADE_FAILED",
                    "RAM 증설 가능 여부가 필수 조건과 달라요.");
            case "minStorageGb" -> new Note("REQUIRED_STORAGE_FAILED", "저장 공간이 " + check.actual()
                    + "로 필수 조건 " + check.expected() + "보다 적어요.");
            case "minScreenInch" -> new Note("REQUIRED_SCREEN_MIN_FAILED", "화면이 " + check.actual()
                    + "으로 필수 조건 " + check.expected() + "보다 작아요.");
            case "maxScreenInch" -> new Note("REQUIRED_SCREEN_MAX_FAILED", "화면이 " + check.actual()
                    + "으로 필수 조건 " + check.expected() + "보다 커요.");
            default -> new Note("REQUIRED_FAILED", "필수 조건을 만족하지 못해요.");
        };
    }
}
