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
        const curatorText = document.querySelector('.home-curator textarea[name="content"]');
        document.querySelectorAll('input[name="home-way"]').forEach((radio) => {
            radio.addEventListener("change", () => {
                const target = radio.value === "ai" ? textarea : curatorText;
                const source = radio.value === "ai" ? curatorText : textarea;
                if (target && source && !target.value && source.value.length <= target.maxLength) {
                    target.value = source.value;
                }
            });
        });
        const stage = document.querySelector("[data-home-stage]");
        const inputLayer = document.querySelector("[data-home-input]");
        const waitingLayer = document.querySelector("[data-waiting]");
        const homeTitle = document.querySelector("[data-home-title]");
        const waitingSentence = document.querySelector("[data-waiting-sentence]");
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
            interpretForm.setAttribute("aria-busy", "true");
            if (submit) submit.setAttribute("aria-disabled", "true");
            if (status) status.textContent = "AI가 문장을 읽고 있어요";
            if (homeTitle) homeTitle.focus({ preventScroll: true });
            if (recoveryTimer !== null) window.clearTimeout(recoveryTimer);
            recoveryTimer = window.setTimeout(recover, 15000);
        };

        restoreSentence();
        if (textarea) {
            textarea.addEventListener("input", persistSentence);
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
            try {
                sessionStorage.setItem("laptopgg.needs-text", sentence);
            } catch {
                // Restricted storage must not block submission.
            }
            showWaiting(sentence);
        });
        window.addEventListener("pageshow", () => {
            if (submitting || (stage && stage.classList.contains("is-waiting"))) recover();
            restoreSentence();
        });
    }

    const needsForm = document.querySelector("[data-needs-form]");
    if (needsForm) {
        const submitButton = needsForm.querySelector("[data-submit-button]");
        const formStatus = needsForm.querySelector("[data-needs-status]");
        const baseCategoryInput = needsForm.querySelector('input[name="baseCategory"]');
        let categoryTemplates = {};
        try {
            categoryTemplates = JSON.parse(needsForm.dataset.categoryTemplates || "{}");
        } catch {
            categoryTemplates = {};
        }
        const dirtyFields = new Set(
            (needsForm.dataset.changedFields || "").split(",").map((value) => value.trim()).filter(Boolean));
        const keyFromInput = (input) => {
            if (input.dataset.fieldKey) return input.dataset.fieldKey;
            const name = input.name || "";
            if (name.startsWith("must_")) return name.slice(5);
            if (name.startsWith("want_")) return name.slice(5);
            return null;
        };
        const formatValue = (value) => {
            if (value === null || value === undefined) return "";
            if (Array.isArray(value)) return value.map(String);
            if (typeof value === "number" && Number.isInteger(value)) return String(value);
            return String(value);
        };
        const syncLabels = () => {
            needsForm.querySelectorAll(".cats2 label, .seg label").forEach((label) => {
                const input = label.querySelector("input");
                if (input) label.classList.toggle("on", input.checked);
            });
            needsForm.querySelectorAll(".sel").forEach((select) => {
                select.classList.toggle("on", select.value !== "");
            });
        };
        const markDirty = (input) => {
            const key = keyFromInput(input);
            if (key) dirtyFields.add(key);
            syncLabels();
        };
        const applyCategoryTemplate = (categoryId) => {
            const fields = categoryTemplates[categoryId];
            if (!fields) return;
            needsForm.querySelectorAll("select[data-field-key]").forEach((select) => {
                const key = select.dataset.fieldKey;
                if (dirtyFields.has(key)) return;
                const entry = fields[key] || {};
                const raw = select.dataset.level === "MUST" ? entry.must : entry.want;
                const formatted = formatValue(raw);
                select.value = Array.isArray(formatted) ? "" : formatted;
            });
            const carry = fields.carry || {};
            const carryValue = formatValue(carry.must !== null && carry.must !== undefined ? carry.must : carry.want);
            needsForm.querySelectorAll('input[name="must_carry"]').forEach((input) => {
                if (!dirtyFields.has("carry")) input.checked = input.value === carryValue;
            });
            const os = fields.os || {};
            const osValues = Array.isArray(os.must) ? os.must : (Array.isArray(os.want) ? os.want : []);
            needsForm.querySelectorAll('input[type="checkbox"][name^="must_"]').forEach((input) => {
                const key = keyFromInput(input);
                if (!key || dirtyFields.has(key)) return;
                const entry = fields[key] || {};
                const values = Array.isArray(entry.must) ? entry.must : (Array.isArray(entry.want) ? entry.want : []);
                input.checked = values.map(String).includes(input.value);
            });
            syncLabels();
        };
        needsForm.querySelectorAll("select.sel").forEach((select) => {
            select.addEventListener("change", () => markDirty(select));
        });
        needsForm.querySelectorAll('input[type="checkbox"], input[type="radio"]').forEach((input) => {
            if (input.name === "category") return;
            input.addEventListener("change", () => markDirty(input));
        });
        needsForm.querySelectorAll('input[name="category"]').forEach((radio) => {
            radio.addEventListener("change", () => {
                if (!radio.checked) return;
                if (baseCategoryInput) baseCategoryInput.value = radio.value;
                applyCategoryTemplate(radio.value);
            });
        });
        syncLabels();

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
        needsForm.addEventListener("submit", (event) => {
            if (submitting) {
                event.preventDefault();
                return;
            }
            submitting = true;
            needsForm.setAttribute("aria-busy", "true");
            setButtonLoading(submitButton, true, "노트북을 찾고 있어요");
            if (formStatus) formStatus.textContent = "노트북을 찾고 있어요";
            if (recoveryTimer !== null) window.clearTimeout(recoveryTimer);
            recoveryTimer = window.setTimeout(recover, 15000);
        });
        window.addEventListener("pageshow", recover);
    }
})();
