ALTER TABLE public.laptop ADD COLUMN manufacturer varchar(32);

UPDATE public.laptop
SET manufacturer = CASE lower((regexp_split_to_array(btrim(name), '\s+'))[1])
    WHEN '삼성' THEN 'SAMSUNG'
    WHEN '삼성전자' THEN 'SAMSUNG'
    WHEN 'samsung' THEN 'SAMSUNG'
    WHEN 'lg' THEN 'LG'
    WHEN 'lg전자' THEN 'LG'
    WHEN 'hp' THEN 'HP'
    WHEN '델' THEN 'DELL'
    WHEN 'dell' THEN 'DELL'
    WHEN '애플' THEN 'APPLE'
    WHEN 'apple' THEN 'APPLE'
    WHEN '마이크로소프트' THEN 'MICROSOFT'
    WHEN 'microsoft' THEN 'MICROSOFT'
    WHEN '레이저' THEN 'RAZER'
    WHEN 'razer' THEN 'RAZER'
    WHEN 'msi' THEN 'MSI'
    WHEN '에이수스' THEN 'ASUS'
    WHEN 'asus' THEN 'ASUS'
    WHEN '레노버' THEN 'LENOVO'
    WHEN 'lenovo' THEN 'LENOVO'
    WHEN '에이서' THEN 'ACER'
    WHEN 'acer' THEN 'ACER'
    WHEN '기가바이트' THEN 'GIGABYTE'
    WHEN 'gigabyte' THEN 'GIGABYTE'
END
WHERE manufacturer IS NULL;

ALTER TABLE public.laptop ALTER COLUMN manufacturer SET NOT NULL;
