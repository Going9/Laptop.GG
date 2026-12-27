(() => {
    const cardTitle = document.querySelector("[data-card-title]");
    if (cardTitle) {
        const focusCardTitle = () => cardTitle.focus();
        focusCardTitle();
        window.addEventListener("pageshow", focusCardTitle);
    }

    const setButtonLoading = (button, busy, busyLabel) => {
        if (!button) return;
        const spinner = button.querySelector(".spin");
        const label = button.querySelector("[data-submit-label]");
        if (spinner) spinner.hidden = !busy;
        if (label) {
            if (!label.dataset.idleLabel) label.dataset.idleLabel = label.textContent;
            label.textContent = busy ? busyLabel : label.dataset.idleLabel;
        }
        if (busy) button.setAttribute("aria-disabled", "true");
        else button.removeAttribute("aria-disabled");
    };

    // Question cards: mark the chosen answer busy immediately and block double presses.
    const askForms = [...document.querySelectorAll("[data-ask-form]")];
    if (askForms.length > 0) {
        let askBusy = false;
        let askRecoveryTimer = null;
        const resetAsk = () => {
            if (askRecoveryTimer !== null) {
                window.clearTimeout(askRecoveryTimer);
                askRecoveryTimer = null;
            }
            askBusy = false;
            askForms.forEach((form) => {
                form.querySelectorAll(".choice").forEach((button) => {
                    button.classList.remove("busy");
                    button.removeAttribute("aria-disabled");
                    const spinner = button.querySelector(".spin");
                    if (spinner) spinner.hidden = true;
                });
            });
            const ask = document.querySelector(".ask");
            if (ask) ask.removeAttribute("aria-busy");
        };
        askForms.forEach((form) => {
            form.addEventListener("submit", (event) => {
                if (askBusy) {
                    event.preventDefault();
                    return;
                }
                askBusy = true;
                const submitter = event.submitter || form.querySelector("button[type=submit]");
                if (submitter) {
                    submitter.classList.add("busy");
                    submitter.setAttribute("aria-disabled", "true");
                    const spinner = submitter.querySelector(".spin");
                    if (spinner) spinner.hidden = false;
                }
                const ask = form.closest(".ask");
                if (ask) ask.setAttribute("aria-busy", "true");
                if (askRecoveryTimer !== null) window.clearTimeout(askRecoveryTimer);
                askRecoveryTimer = window.setTimeout(resetAsk, 15000);
            });
        });
        window.addEventListener("pageshow", resetAsk);
    }

    const textarea = document.getElementById("needs-text");
    const interpretForm = document.querySelector(".interpret-form");
    if (interpretForm) {
        const stage = document.querySelector("[data-home-stage]");
        const inputLayer = document.querySelector("[data-home-input]");
        const waitingLayer = document.querySelector("[data-waiting]");
        const homeTitle = document.querySelector("[data-home-title]");
        const waitingSentence = document.querySelector("[data-waiting-sentence]");
        const examplesWrap = document.querySelector("[data-examples]");
        const exampleButtons = [...document.querySelectorAll("[data-example-text]")];
        const submit = interpretForm.querySelector(".home-submit");
        const status = interpretForm.ownerDocument.querySelector("[data-interpret-status]");
        const idleTitle = homeTitle ? homeTitle.textContent : "";
        let submitting = false;
        let recoveryTimer = null;
        let pendingSentence = null;

        const persistSentence = () => {
            if (!textarea) return;
            try {
                const current = history.state && typeof history.state === "object" ? history.state : {};
                const next = { ...current };
                if (textarea.value) next.homeSentence = textarea.value;
                else delete next.homeSentence;
                history.replaceState(next, "");
            } catch {
                // History state can be unavailable in restricted browser modes.
            }
        };
        const restoreSentence = () => {
            if (!textarea || textarea.value) return;
            try {
                const state = history.state;
                if (state && typeof state === "object" && typeof state.homeSentence === "string") {
                    textarea.value = state.homeSentence;
                }
            } catch {
                // History state can be unavailable in restricted browser modes.
            }
        };
        const syncExamples = () => {
            const hasText = Boolean(textarea && textarea.value.trim() !== "");
            const hidden = hasText || submitting;
            if (examplesWrap) {
                examplesWrap.classList.toggle("examples-hidden", hidden);
                examplesWrap.setAttribute("aria-hidden", String(hidden));
                examplesWrap.inert = hidden;
                if (hidden) examplesWrap.setAttribute("inert", "");
                else examplesWrap.removeAttribute("inert");
            }
        };

        const recover = () => {
            if (recoveryTimer !== null) {
                window.clearTimeout(recoveryTimer);
                recoveryTimer = null;
            }
            const wasSubmitting = submitting;
            submitting = false;
            if (textarea && pendingSentence && !textarea.value) textarea.value = pendingSentence;
            if (stage) stage.classList.remove("is-waiting");
            if (homeTitle) homeTitle.textContent = idleTitle;
            if (inputLayer) {
                inputLayer.removeAttribute("aria-hidden");
                inputLayer.removeAttribute("inert");
                inputLayer.inert = false;
            }
            if (waitingLayer) {
                waitingLayer.setAttribute("aria-hidden", "true");
                waitingLayer.setAttribute("inert", "");
                waitingLayer.inert = true;
            }
            if (waitingSentence) waitingSentence.textContent = "";
            interpretForm.removeAttribute("aria-busy");
            if (submit) submit.removeAttribute("aria-disabled");
            if (status) status.textContent = "";
            pendingSentence = null;
            syncExamples();
            if (wasSubmitting && textarea) textarea.focus({ preventScroll: true });
        };

        const showWaiting = (sentence) => {
            pendingSentence = sentence;
            if (stage) stage.classList.add("is-waiting");
            if (homeTitle) homeTitle.textContent = "AI가 문장을 읽고 있어요";
            if (waitingSentence) waitingSentence.textContent = sentence;
            if (inputLayer) {
                inputLayer.setAttribute("aria-hidden", "true");
                inputLayer.setAttribute("inert", "");
                inputLayer.inert = true;
            }
            if (waitingLayer) {
                waitingLayer.removeAttribute("aria-hidden");
                waitingLayer.removeAttribute("inert");
                waitingLayer.inert = false;
            }
            syncExamples();
            interpretForm.setAttribute("aria-busy", "true");
            if (submit) submit.setAttribute("aria-disabled", "true");
            if (status) status.textContent = "AI가 문장을 읽고 있어요";
            if (homeTitle) homeTitle.focus({ preventScroll: true });
            if (recoveryTimer !== null) window.clearTimeout(recoveryTimer);
            recoveryTimer = window.setTimeout(recover, 15000);
        };

        restoreSentence();
        exampleButtons.forEach((button) => {
            button.hidden = false;
            button.addEventListener("click", () => {
                if (!textarea || submitting) return;
                textarea.value = button.dataset.exampleText || "";
                textarea.dispatchEvent(new Event("input", { bubbles: true }));
                persistSentence();
                if (typeof interpretForm.requestSubmit === "function") {
                    interpretForm.requestSubmit();
                } else if (interpretForm.dispatchEvent(new Event("submit", { bubbles: true, cancelable: true }))) {
                    interpretForm.submit();
                }
            });
        });
        if (textarea) {
            textarea.addEventListener("input", () => {
                persistSentence();
                syncExamples();
            });
        }
        interpretForm.addEventListener("submit", (event) => {
            if (submitting) {
                event.preventDefault();
                return;
            }
            if (!textarea || textarea.value.trim() === "") return;
            submitting = true;
            const sentence = textarea.value;
            persistSentence();
            showWaiting(sentence);
        });
        window.addEventListener("pageshow", () => {
            if (submitting || (stage && stage.classList.contains("is-waiting"))) recover();
            else syncExamples();
            restoreSentence();
            syncExamples();
        });
        syncExamples();
    }

    const budgetInput = document.getElementById("budget");
    const budgetPresets = [...document.querySelectorAll("[data-budget-preset]")];
    if (budgetInput && budgetPresets.length > 0) {
        const syncPresetState = () => {
            const current = budgetInput.value.trim();
            budgetPresets.forEach((button) => {
                const active = current !== "" && Number(current) === Number(button.dataset.budgetPreset);
                button.setAttribute("aria-pressed", String(active));
            });
        };
        budgetPresets.forEach((button) => {
            button.hidden = false;
            button.addEventListener("click", () => {
                budgetInput.value = button.dataset.budgetPreset || "";
                budgetInput.dispatchEvent(new Event("input", { bubbles: true }));
                budgetInput.focus();
            });
        });
        budgetInput.addEventListener("input", syncPresetState);
        syncPresetState();
    }

    const MAX_ALSO = 3;
    const alsoInputs = [...document.querySelectorAll('input[name="also"]')];
    const alsoLabels = [...document.querySelectorAll("[data-also-label]")];
    const purposeInputs = [...document.querySelectorAll('input[name="purpose"]')];

    const syncAlsoLimit = () => {
        if (alsoInputs.length === 0) return;
        const checked = alsoInputs.filter((input) => input.checked && !input.closest("[hidden]")).length;
        alsoInputs.forEach((input) => {
            input.disabled = !input.checked && checked >= MAX_ALSO;
        });
    };

    const syncPrimaryPurpose = () => {
        const selected = purposeInputs.find((input) => input.checked)?.value;
        alsoLabels.forEach((label) => {
            const input = label.querySelector('input[name="also"]');
            const primary = Boolean(input && selected && input.value === selected);
            label.hidden = primary;
            if (primary && input && input.checked) {
                input.checked = false;
            }
        });
        syncAlsoLimit();
    };

    if (alsoInputs.length > 0) {
        alsoInputs.forEach((input) => input.addEventListener("change", syncAlsoLimit));
        purposeInputs.forEach((input) => input.addEventListener("change", syncPrimaryPurpose));
        syncPrimaryPurpose();
    }

    const needsForm = document.querySelector("[data-needs-form]");
    if (needsForm) {
        const osField = document.getElementById("field-os");
        const osInputs = [...needsForm.querySelectorAll('input[name="os"]')];
        const osError = document.getElementById("os-error");
        const submitButton = needsForm.querySelector("[data-submit-button]");
        const formStatus = needsForm.querySelector("[data-needs-status]");
        const mustBoxes = [...needsForm.querySelectorAll('input[name="must"]')];
        const hasValue = (id) => {
            const input = document.getElementById(id);
            return Boolean(input && input.value.trim() !== "");
        };
        const mustHasValue = (value) => {
            if (value === "weight") return hasValue("maxWeight");
            if (value === "ram") return hasValue("minRam");
            if (value === "storage") return hasValue("minStorage");
            if (value === "screen") return hasValue("minScreen") || hasValue("maxScreen");
            return true;
        };
        const pruneEmptyMust = () => {
            mustBoxes.forEach((box) => {
                if (["weight", "ram", "storage", "screen"].includes(box.value)) {
                    box.disabled = box.checked && !mustHasValue(box.value);
                }
            });
        };
        const restoreMust = () => {
            mustBoxes.forEach((box) => {
                box.disabled = false;
            });
        };
        let submitting = false;
        let recoveryTimer = null;
        const recover = () => {
            if (recoveryTimer !== null) {
                window.clearTimeout(recoveryTimer);
                recoveryTimer = null;
            }
            submitting = false;
            needsForm.removeAttribute("aria-busy");
            setButtonLoading(submitButton, false, "");
            if (formStatus) formStatus.textContent = "";
        };
        const showOsError = () => {
            if (osError) {
                osError.hidden = false;
                osError.textContent = "운영체제를 하나 이상 골라 주세요.";
            }
            if (osField) {
                osField.setAttribute("aria-invalid", "true");
                osField.focus();
            }
        };
        const clearOsError = () => {
            if (osError) {
                osError.textContent = "";
                osError.hidden = true;
            }
            if (osField) osField.removeAttribute("aria-invalid");
        };
        if (osInputs.length > 0) {
            osInputs.forEach((input) => input.addEventListener("change", () => {
                if (osInputs.some((item) => item.checked)) clearOsError();
            }));
        }
        needsForm.addEventListener("submit", (event) => {
            if (submitting) {
                event.preventDefault();
                return;
            }
            if (osInputs.length > 0 && !osInputs.some((item) => item.checked)) {
                event.preventDefault();
                showOsError();
                return;
            }
            clearOsError();
            pruneEmptyMust();
            submitting = true;
            needsForm.setAttribute("aria-busy", "true");
            setButtonLoading(submitButton, true, "노트북을 찾고 있어요");
            if (formStatus) formStatus.textContent = "노트북을 찾고 있어요";
            if (recoveryTimer !== null) window.clearTimeout(recoveryTimer);
            recoveryTimer = window.setTimeout(recover, 15000);
        });
        window.addEventListener("pageshow", () => {
            restoreMust();
            recover();
        });
    }
})();
