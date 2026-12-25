document.querySelectorAll('[data-product-image]').forEach((image) => {
    const showPlaceholder = () => {
        if (image.getAttribute('src') === '/image-placeholder.svg') return;
        image.src = '/image-placeholder.svg';
    };
    image.addEventListener('error', showPlaceholder);
    if (image.complete && image.naturalWidth === 0) showPlaceholder();
});

const previewUrl = document.querySelector('[data-preview-url]');
if (previewUrl) {
    previewUrl.addEventListener('change', () => {
        const image = document.querySelector('.edit-preview [data-product-image]');
        if (!image) return;
        try {
            const url = new URL(previewUrl.value);
            image.src = url.protocol === 'https:' && !url.username && !url.password
                ? url.href : '/image-placeholder.svg';
        } catch {
            image.src = '/image-placeholder.svg';
        }
    });
}

document.querySelectorAll('form[data-confirm-hide]').forEach((form) => {
    form.addEventListener('submit', (event) => {
        if (!window.confirm('이 상품을 추천과 공개 도감에서 숨길까요? 등록 정보는 삭제되지 않습니다.')) {
            event.preventDefault();
        }
    });
});

const shareButton = document.querySelector('[data-share-result]');
const shareStatus = document.querySelector('[data-share-status]');
if (shareButton) {
    shareButton.hidden = false;
    const announce = (message) => {
        if (shareStatus) shareStatus.textContent = message;
    };
    const copyUrl = async () => {
        try {
            if (navigator.clipboard && typeof navigator.clipboard.writeText === 'function') {
                await navigator.clipboard.writeText(window.location.href);
                announce('주소를 복사했어요.');
                return;
            }
        } catch {
            // Fall back to a temporary text field when the clipboard API is unavailable.
        }
        try {
            const field = document.createElement('textarea');
            field.value = window.location.href;
            field.className = 'sr-only';
            field.setAttribute('readonly', '');
            document.body.appendChild(field);
            field.select();
            const copied = document.execCommand('copy');
            field.remove();
            announce(copied ? '주소를 복사했어요.' : '주소를 복사하지 못했어요.');
        } catch {
            announce('주소를 복사하지 못했어요.');
        }
    };
    shareButton.addEventListener('click', async () => {
        if (navigator.share) {
            try {
                await navigator.share({ title: document.title, url: window.location.href });
                announce('공유했어요.');
                return;
            } catch (error) {
                if (error && error.name === 'AbortError') return;
            }
        }
        await copyUrl();
    });
}

document.addEventListener('click', (event) => {
    const target = event.target instanceof Element ? event.target.closest('[data-track-event]') : null;
    if (!target || typeof navigator.sendBeacon !== 'function') return;
    const payload = {
        event: target.dataset.trackEvent,
        slot: target.dataset.trackSlot || 'A',
    };
    const laptopId = Number(target.dataset.trackLaptopId);
    if (Number.isInteger(laptopId) && laptopId > 0) payload.laptopId = laptopId;
    if (target.dataset.trackPurpose) payload.purpose = target.dataset.trackPurpose;
    const budget = Number(target.dataset.trackBudget);
    if (Number.isInteger(budget) && budget >= 0) payload.budget = budget;
    if (target.dataset.trackCarry) payload.carry = target.dataset.trackCarry;
    const os = (target.dataset.trackOs || '').split(',').map((value) => value.trim()).filter(Boolean);
    if (os.length > 0) payload.os = os;
    const blob = new Blob([JSON.stringify(payload)], { type: 'application/json' });
    navigator.sendBeacon('/api/events', blob);
});

const compareForm = document.querySelector('[data-compare-form]');
if (compareForm) {
    const boxes = [...compareForm.querySelectorAll('[data-compare-checkbox]')];
    const bar = compareForm.querySelector('[data-compare-bar]');
    const status = compareForm.querySelector('[data-compare-status]');
    const submit = compareForm.querySelector('[data-compare-submit]');
    const checkedCount = () => boxes.filter((box) => box.checked).length;
    const syncCompare = (message) => {
        const count = checkedCount();
        boxes.forEach((box) => {
            box.disabled = !box.checked && count >= 3;
        });
        if (bar) bar.hidden = count < 2;
        if (submit) submit.textContent = count >= 2 ? `${count}개 비교하기` : '비교하기';
        if (status) {
            status.textContent = message || (count >= 2
                ? `${count}개를 골랐어요.`
                : '2개에서 3개를 고르면 비교할 수 있어요.');
        }
    };
    boxes.forEach((box) => {
        box.addEventListener('change', () => {
            if (box.checked && checkedCount() > 3) {
                box.checked = false;
                syncCompare('3개까지 고를 수 있어요.');
                return;
            }
            syncCompare();
        });
    });
    compareForm.addEventListener('submit', (event) => {
        const count = checkedCount();
        if (count < 2 || count > 3) {
            event.preventDefault();
            syncCompare('2개에서 3개를 골라 주세요.');
        }
    });
    syncCompare();
}

const copyText = async (text, button) => {
    const announce = (message) => {
        if (button) button.textContent = message;
    };
    try {
        if (navigator.clipboard && typeof navigator.clipboard.writeText === 'function') {
            await navigator.clipboard.writeText(text);
            announce('복사했어요');
            return;
        }
    } catch {
        // Fall back to a temporary text field below.
    }
    try {
        const field = document.createElement('textarea');
        field.value = text;
        field.className = 'sr-only';
        field.setAttribute('readonly', '');
        document.body.appendChild(field);
        field.select();
        const copied = document.execCommand('copy');
        field.remove();
        announce(copied ? '복사했어요' : '복사하지 못했어요');
    } catch {
        announce('복사하지 못했어요');
    }
};

const blockText = (block) => {
    const content = block.querySelector('[data-copy-content]');
    if (!content) return '';
    return [...content.querySelectorAll('li')].map((item) => {
        const sentence = item.querySelector('.question-text');
        if (sentence) return sentence.textContent.trim();
        const clone = item.cloneNode(true);
        clone.querySelectorAll('button').forEach((button) => button.remove());
        return clone.textContent.trim();
    }).filter(Boolean).join('\n');
};

document.querySelectorAll('[data-copy-block-button]').forEach((button) => {
    button.addEventListener('click', () => {
        const block = button.closest('[data-copy-block]');
        if (block) copyText(blockText(block), button);
    });
});

document.querySelectorAll('[data-copy-sentence]').forEach((button) => {
    button.addEventListener('click', () => {
        const item = button.closest('li');
        const sentence = item ? item.querySelector('.question-text') : null;
        if (sentence) copyText(sentence.textContent.trim(), button);
    });
});
