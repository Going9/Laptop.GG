CREATE TABLE ai_usage (
    usage_date date NOT NULL,
    feature varchar(32) NOT NULL,
    model varchar(64) NOT NULL,
    calls int NOT NULL DEFAULT 0,
    failures int NOT NULL DEFAULT 0,
    input_tokens bigint NOT NULL DEFAULT 0,
    cached_input_tokens bigint NOT NULL DEFAULT 0,
    output_tokens bigint NOT NULL DEFAULT 0,
    cost_micro_usd bigint NOT NULL DEFAULT 0,
    PRIMARY KEY (usage_date, feature, model)
);
