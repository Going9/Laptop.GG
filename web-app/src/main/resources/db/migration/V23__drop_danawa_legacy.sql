DROP TABLE public.recommendation_score;
DROP TABLE public.laptop_profile;
DROP TABLE public.laptop_price_history;
DROP TABLE public.laptop_usage;
DROP TABLE public.crawler_run;
DROP TABLE public.comment_invalid_legacy;

DROP INDEX public.idx_laptop_recommend_price_weight;
DROP INDEX public.idx_laptop_recommend_price_screen;

ALTER TABLE public.laptop
    DROP COLUMN detail_page,
    DROP COLUMN product_code,
    DROP COLUMN last_detailed_crawled_at;
