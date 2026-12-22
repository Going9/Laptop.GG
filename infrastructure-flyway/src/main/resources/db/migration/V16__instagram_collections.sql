CREATE TABLE instagram_collection (
    slug varchar(64) PRIMARY KEY,
    title varchar(120) NOT NULL,
    post_code varchar(64) NOT NULL,
    posted_on date NOT NULL,
    product_ids varchar(255) NOT NULL
);
-- Editorial order is stable even if one of the referenced products is later removed.
INSERT INTO instagram_collection (slug,title,post_code,posted_on,product_ids)
VALUES ('design-2027','디자인과 노트북, 맥북 꼭 사야 함?','DhPmLhEkhoM',DATE '2026-12-22','4955,1284,8626');
