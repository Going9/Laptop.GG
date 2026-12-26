(() => {
    const cardTitle = document.querySelector("[data-card-title]");
    if (cardTitle) {
        const focusCardTitle = () => cardTitle.focus();
        focusCardTitle();
        window.addEventListener("pageshow", focusCardTitle);
    }

    const textarea = document.getElementById("needs-text");
    document.querySelectorAll("[data-example-text]").forEach((button) => {
        button.hidden = false;
        button.addEventListener("click", () => {
            if (!textarea) return;
            textarea.value = button.dataset.exampleText || "";
            textarea.dispatchEvent(new Event("input", { bubbles: true }));
            textarea.focus();
        });
    });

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

    const interpretForm = document.querySelector(".interpret-form");
    if (interpretForm) {
        const submit = interpretForm.querySelector(".home-submit");
        const status = interpretForm.querySelector("[data-interpret-status]");
        const idleLabel = submit ? submit.textContent : "";
        let submitting = false;
        let recoveryTimer = null;
        const recover = () => {
            if (recoveryTimer !== null) {
                window.clearTimeout(recoveryTimer);
                recoveryTimer = null;
            }
            submitting = false;
            interpretForm.removeAttribute("aria-busy");
            if (submit) {
                submit.textContent = idleLabel;
                submit.removeAttribute("aria-disabled");
            }
            if (status) status.textContent = "";
        };
        interpretForm.addEventListener("submit", (event) => {
            if (submitting) {
                event.preventDefault();
                return;
            }
            submitting = true;
            interpretForm.setAttribute("aria-busy", "true");
            if (submit) {
                submit.textContent = "노트북을 찾고 있어요";
                submit.setAttribute("aria-disabled", "true");
            }
            if (status) status.textContent = "노트북을 찾고 있어요";
            if (recoveryTimer !== null) window.clearTimeout(recoveryTimer);
            recoveryTimer = window.setTimeout(recover, 15000);
        });
        window.addEventListener("pageshow", recover);
    }

    const needsForm = document.querySelector("[data-needs-form]");
    if (needsForm) {
        const osField = document.getElementById("field-os");
        const osInputs = [...needsForm.querySelectorAll('input[name="os"]')];
        const osError = document.getElementById("os-error");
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
            needsForm.addEventListener("submit", (event) => {
                if (osInputs.some((item) => item.checked)) {
                    clearOsError();
                    return;
                }
                event.preventDefault();
                showOsError();
            });
        }
    }
})();
