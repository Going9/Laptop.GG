ALTER TABLE public.laptop
    ADD COLUMN affiliate_url varchar(2048),
    ADD COLUMN affiliate_active boolean NOT NULL DEFAULT false,
    ADD COLUMN recommendation_reason varchar(1000),
    ADD CONSTRAINT chk_laptop_active_affiliate CHECK (NOT affiliate_active OR affiliate_url IS NOT NULL);

CREATE UNIQUE INDEX uq_laptop_affiliate_url ON public.laptop(affiliate_url) WHERE affiliate_url IS NOT NULL;
