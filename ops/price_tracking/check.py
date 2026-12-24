"""Offline price decision test. No HTTP targets, affiliate clicks, API client or DB writes."""
import json
import re
import shutil
from concurrent.futures import ThreadPoolExecutor
from html import escape
from urllib.parse import quote

from selenium import webdriver
from selenium.webdriver.chrome.service import Service
from selenium.webdriver.common.by import By

# Matches the canonical sourceProductUrl written by the catalog, not a partner URL.
ID = r"[1-9][0-9]{0,18}"
OFFER_URL = re.compile(rf"https://www\.coupang\.com/vp/products/{ID}\?itemId={ID}&vendorItemId={ID}")


def candidate(driver, source):
    if not isinstance(source, str) or not OFFER_URL.fullmatch(source):
        return "no_exact_source", None
    scripts = driver.find_elements(By.CSS_SELECTOR, 'script[type="application/ld+json"]')
    try:
        objects = [json.loads(s.get_attribute("textContent")) for s in scripts]
    except ValueError:
        return "invalid_data", None
    products = [o for o in objects if isinstance(o, dict) and o.get("@type") == "Product"]
    if len(products) != 1:
        return "no_unique_product", None
    offer = products[0].get("offers")
    if not isinstance(offer, dict) or offer.get("@type") != "Offer" or offer.get("url") != source:
        return "no_exact_offer", None
    if offer.get("availability") != "https://schema.org/InStock" or offer.get("priceCurrency") != "KRW":
        return "not_available_in_krw", None
    raw = str(offer.get("price", ""))
    if not re.fullmatch(r"[1-9][0-9]{0,9}", raw) or int(raw) > 2_147_483_647:
        return "invalid_price", None
    return "candidate", int(raw)


def run_batch(cases):
    options = webdriver.ChromeOptions()
    options.add_argument("--headless=new")
    options.add_argument("--disable-background-networking")
    options.add_argument("--disable-dev-shm-usage")
    # No user profile; this harness only navigates fixed, inline synthetic documents.
    with webdriver.Chrome(service=Service(shutil.which("chromedriver")), options=options) as driver:
        driver.set_page_load_timeout(10)
        rows = []
        for name, source, payload, expected in cases:
            html = '<meta http-equiv="Content-Security-Policy" content="default-src \'none\'">'
            if payload is not None:
                html += '<script type="application/ld+json">' + json.dumps(payload) + '</script>'
            else:
                html += '<p>' + escape("Access denied") + '</p>'
            driver.get("data:text/html;charset=utf-8," + quote(html, safe=""))
            status, price = candidate(driver, source)
            row = {"case": name, "status": status, "candidatePrice": price}
            if (status, price) != expected:
                raise RuntimeError(f"{name}: expected {expected}, got {row}")
            rows.append(row)
        return rows


def main():
    # Not real listings. The URL is identity metadata only; never pass it to driver.get().
    source = "https://www.coupang.com/vp/products/1?itemId=2&vendorItemId=3"
    def product(**changes):
        return {"@type": "Product", "offers": {"@type": "Offer", "url": source,
                "price": "949000", "priceCurrency": "KRW", "availability": "https://schema.org/InStock", **changes}}
    cases = [
        ("exact", source, product(), ("candidate", 949000)),
        ("missing-source", None, product(), ("no_exact_source", None)),
        ("affiliate", "https://link.coupang.com/a/example", product(), ("no_exact_source", None)),
        ("product-only", source.split("?")[0], product(), ("no_exact_source", None)),
        ("other-option", source, product(url=source.replace("itemId=2", "itemId=4")), ("no_exact_offer", None)),
        ("other-seller", source, product(url=source[:-1] + "4"), ("no_exact_offer", None)),
        ("blocked", source, None, ("no_unique_product", None)),
        ("sold-out", source, product(availability="https://schema.org/OutOfStock"), ("not_available_in_krw", None)),
        ("foreign-currency", source, product(priceCurrency="USD"), ("not_available_in_krw", None)),
        ("range", source, product(**{"@type": "AggregateOffer"}), ("no_exact_offer", None)),
        ("zero", source, product(price=0), ("invalid_price", None)),
    ]
    with ThreadPoolExecutor(max_workers=2) as pool:
        rows = [r for batch in pool.map(run_batch, (cases[::2], cases[1::2])) for r in batch]
    print(json.dumps({"mode": "synthetic_fixture", "databaseWrites": 0,
                      "results": sorted(rows, key=lambda r: r["case"])}, indent=2))


if __name__ == "__main__":
    main()
