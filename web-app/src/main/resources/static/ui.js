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
            image.src = url.protocol === 'https:' && !url.username && !url.password ? url.href : '/image-placeholder.svg';
        } catch {
            image.src = '/image-placeholder.svg';
        }
    });
}

document.querySelectorAll('form[data-confirm-hide]').forEach(form => {
    form.addEventListener('submit', event => {
        if (!window.confirm('이 상품을 추천과 공개 도감에서 숨길까요? 등록 정보는 삭제되지 않습니다.')) event.preventDefault();
    });
});
