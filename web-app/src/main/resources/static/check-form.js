(() => {
    const checkForm = document.querySelector('[data-check-form]');
    if (!checkForm) return;
    const checkSearchForm = document.querySelector('[data-check-search]');
    const conditionKeys = new Set([
        'budget', 'purpose', 'also', 'carry', 'os', 'license', 'priority', 'charger',
        'maxWeight', 'minRam', 'ramUpgrade', 'minStorage', 'minScreen', 'maxScreen', 'must',
    ]);
    const purposeInputs = [...checkForm.querySelectorAll('input[name="purpose"]')];
    const alsoInputs = [...checkForm.querySelectorAll('input[name="also"]')];
    const alsoLabels = [...checkForm.querySelectorAll('[data-also-label]')];
    const osInputs = [...checkForm.querySelectorAll('input[name="os"]')];
    const MAX_ALSO = 3;

    const syncAlsoLimit = () => {
        if (alsoInputs.length === 0) return;
        const checked = alsoInputs.filter((input) => input.checked && !input.closest('[hidden]')).length;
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
        alsoInputs.forEach((input) => input.addEventListener('change', syncAlsoLimit));
        purposeInputs.forEach((input) => input.addEventListener('change', syncPrimaryPurpose));
        syncPrimaryPurpose();
    }

    if (checkSearchForm) {
        checkSearchForm.addEventListener('submit', () => {
            checkSearchForm.querySelectorAll('[data-condition-mirror]').forEach((input) => input.remove());
            const grouped = new Map();
            for (const [rawKey, rawValue] of new FormData(checkForm).entries()) {
                if (!conditionKeys.has(rawKey)) continue;
                const key = rawKey;
                const value = String(rawValue);
                if (!grouped.has(key)) grouped.set(key, []);
                if (!grouped.get(key).includes(value)) grouped.get(key).push(value);
            }
            if (osInputs.length > 0 && !grouped.has('os')) {
                grouped.set('os', ['']);
            }
            for (const [key, values] of grouped) {
                for (const value of values) {
                    const input = document.createElement('input');
                    input.type = 'hidden';
                    input.name = key;
                    input.value = value;
                    input.dataset.conditionMirror = '';
                    checkSearchForm.appendChild(input);
                }
            }
        });
    }

    checkForm.addEventListener('submit', () => {
        checkForm.querySelectorAll('[data-empty-os]').forEach((input) => input.remove());
        if (osInputs.length > 0 && !osInputs.some((input) => input.checked)) {
            const input = document.createElement('input');
            input.type = 'hidden';
            input.name = 'os';
            input.value = '';
            input.dataset.emptyOs = '';
            checkForm.appendChild(input);
        }
    });

    const interpretForm = document.querySelector('.interpret-check-form');
    if (interpretForm) {
        const submitButton = interpretForm.querySelector('[data-submit-button]');
        const submitLabel = interpretForm.querySelector('[data-submit-label]');
        const spinner = interpretForm.querySelector('.spin');
        const status = document.querySelector('[data-check-interpret-status]');
        const idleLabel = submitLabel ? submitLabel.textContent : '';
        let submitting = false;
        let recoveryTimer = null;
        const recover = () => {
            if (recoveryTimer !== null) {
                window.clearTimeout(recoveryTimer);
                recoveryTimer = null;
            }
            submitting = false;
            interpretForm.removeAttribute('aria-busy');
            if (submitButton) submitButton.removeAttribute('aria-disabled');
            if (submitLabel) submitLabel.textContent = idleLabel;
            if (spinner) spinner.hidden = true;
            if (status) status.textContent = '';
        };
        interpretForm.addEventListener('submit', (event) => {
            if (submitting) {
                event.preventDefault();
                return;
            }
            submitting = true;
            interpretForm.setAttribute('aria-busy', 'true');
            if (submitButton) submitButton.setAttribute('aria-disabled', 'true');
            if (submitLabel) submitLabel.textContent = 'AI가 문장을 읽고 있어요';
            if (spinner) spinner.hidden = false;
            if (status) status.textContent = 'AI가 문장을 읽고 있어요';
            if (recoveryTimer !== null) window.clearTimeout(recoveryTimer);
            recoveryTimer = window.setTimeout(recover, 15000);
        });
        window.addEventListener('pageshow', recover);
    }
})();
