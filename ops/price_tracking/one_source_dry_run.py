"""One authorized, read-only retailer page check. Not for scheduled use."""
import json
import re
import shutil

from selenium import webdriver
from selenium.common.exceptions import WebDriverException
from selenium.webdriver.chrome.service import Service
from selenium.webdriver.common.by import By
from check import candidate, OFFER_URL

# DB record #8630 verified by read-only LaptopGG admin GET.
SOURCE = "https://www.coupang.com/vp/products/9522048433?itemId=28386851360&vendorItemId=95338396732"
assert OFFER_URL.fullmatch(SOURCE)


def main():
    report = {"dbId": 8630, "mode": "authorized_one_source_dry_run", "source": SOURCE,
              "navigations": 0, "databaseWrites": 0, "candidatePrice": None, "status": "not_run"}
    options = webdriver.ChromeOptions()
    options.add_argument("--headless=new")
    options.add_argument("--disable-dev-shm-usage")
    options.set_capability("goog:loggingPrefs", {"performance": "ALL"})
    try:
        with webdriver.Chrome(service=Service(shutil.which("chromedriver")), options=options) as driver:
            driver.set_page_load_timeout(25)
            report["navigations"] = 1
            driver.get(SOURCE)
            for entry in driver.get_log("performance"):
                message = json.loads(entry["message"])["message"]
                if message["method"] == "Network.responseReceived":
                    params = message["params"]
                    if params.get("type") == "Document" and params["response"].get("url") == SOURCE:
                        report["documentHttpStatus"] = int(params["response"]["status"])
            title = driver.title.lower()
            body = driver.find_element(By.TAG_NAME, "body").text.lower()[:6000]
            if report.get("documentHttpStatus", 200) >= 400 or any(
                phrase in title or phrase in body for phrase in (
                    "access denied", "request blocked", "captcha", "verify you are human",
                    "too many requests", "접근이 거부", "접근 제한", "보안 문자", "자동입력 방지",
                )
            ):
                report["status"] = "access_denied_or_challenge"
            elif driver.current_url != SOURCE:
                report["status"] = "redirect_or_option_mismatch"
            else:
                status, amount = candidate(driver, SOURCE)
                report["status"] = status
                if status == "candidate":
                    prices = [element.text.strip() for element in
                              driver.find_elements(By.CSS_SELECTOR, ".prod-price .total-price")
                              if element.is_displayed()]
                    pattern = r"([0-9]+(?:,[0-9]{3})*)\s*원"
                    match = re.fullmatch(pattern, prices[0]) if len(prices) == 1 else None
                    if match and int(match[1].replace(",", "")) == amount:
                        report["candidatePrice"] = amount
                        report["status"] = "ordinary_price_match"
                    else:
                        report["status"] = "displayed_ordinary_price_not_verified"
    except WebDriverException as exc:
        report["status"] = "browser_error"
        report["errorType"] = type(exc).__name__
    print(json.dumps(report, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
