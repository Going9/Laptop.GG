ALTER TABLE laptop ADD COLUMN color_gamut VARCHAR(255);
ALTER TABLE laptop ADD COLUMN gamut_source_url VARCHAR(2048);
ALTER TABLE laptop ADD COLUMN delta_e NUMERIC(7,4);
ALTER TABLE laptop ADD COLUMN delta_e_qualifier VARCHAR(2);
ALTER TABLE laptop ADD COLUMN delta_e_method VARCHAR(255);
ALTER TABLE laptop ADD COLUMN accuracy_source_url VARCHAR(2048);
ALTER TABLE laptop ADD COLUMN color_evidence_note VARCHAR(1000);
ALTER TABLE laptop ADD CONSTRAINT ck_laptop_gamut_evidence CHECK (
    (color_gamut IS NULL AND gamut_source_url IS NULL) OR
    (color_gamut IS NOT NULL AND gamut_source_url IS NOT NULL)
);
ALTER TABLE laptop ADD CONSTRAINT ck_laptop_accuracy_evidence CHECK (
    (delta_e IS NULL AND delta_e_qualifier IS NULL AND delta_e_method IS NULL AND accuracy_source_url IS NULL) OR
    (delta_e IS NOT NULL AND delta_e BETWEEN 0 AND 999 AND delta_e_qualifier IS NOT NULL
        AND delta_e_qualifier IN ('LT','LE','EQ') AND accuracy_source_url IS NOT NULL)
);
