-- Privacy-free daily aggregates for behavior and demand analysis.
-- No IP, cookie, account, user-entered sentence, or User-Agent is stored.
CREATE TABLE insight_daily (
    event_date date NOT NULL,
    event varchar(32) NOT NULL,
    slot varchar(16) NOT NULL DEFAULT '',
    laptop_id bigint NOT NULL DEFAULT 0,
    purpose varchar(24) NOT NULL DEFAULT '',
    budget_band int NOT NULL DEFAULT 0,
    carry varchar(16) NOT NULL DEFAULT '',
    os_key varchar(48) NOT NULL DEFAULT '',
    count bigint NOT NULL,
    PRIMARY KEY (event_date, event, slot, laptop_id, purpose, budget_band, carry, os_key)
);
CREATE INDEX idx_insight_daily_event_date ON insight_daily (event_date);
