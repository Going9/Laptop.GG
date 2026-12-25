(() => {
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
})();
