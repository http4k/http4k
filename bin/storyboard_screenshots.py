#!/usr/bin/env python3

# Runs the Storyboard showcase tests and takes the product screenshots from their reports.
# Needs Google Chrome (or CHROME=<path>) and cwebp.
#
# Usage: bin/storyboard_screenshots.py <output-dir>
#   e.g. bin/storyboard_screenshots.py ../www/src/website/content/_sites/storyboard

import html
import os
import pathlib
import re
import subprocess
import sys
import tempfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
REPORTS = ROOT / "aether/storyboard/build/reports/http4k/storyboard/org/http4k/storyboard/showcase"
REPORT = "a customer orders a flat white.html"
CHROME = os.environ.get("CHROME", "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome")

SHOTS = [
    ("story", "ShowcaseSlideshowTest", "story", "Today's menu"),
    ("context", "ShowcaseSlideshowTest", "context", "The request path"),
    ("code", "ShowcaseSlideshowTest", "context", "The test behind this story"),
    ("detail-http", "ShowcaseSlideshowTest", "detail", "CLIENT POST /api/orders"),
    ("detail-sql", "ShowcaseSlideshowTest", "detail", "postgresql INSERT"),
    ("detail-webdriver", "ShowcaseSlideshowTest", "detail", "sendKeys 'Ada' [By.id: name]"),
    ("theme", "ShowcaseThemedSlideshowTest", "story", "Today's menu"),
    ("page", "ShowcasePageTest", "story", None),
]

# Headless Chrome stops smooth scrolling part-way, which leaves the strip centred on the wrong frame.
INSTANT_SCROLL = """<script>(function () {
  var instant = function (o) { return Object.assign({}, typeof o === 'object' ? o : {}, {behavior: 'instant'}); };
  ['scrollTo', 'scrollBy'].forEach(function (m) {
    var original = Element.prototype[m];
    Element.prototype[m] = function (o, y) { return typeof o === 'object' ? original.call(this, instant(o)) : original.call(this, o, y); };
  });
  var scrollIntoView = Element.prototype.scrollIntoView;
  Element.prototype.scrollIntoView = function (o) { return scrollIntoView.call(this, instant(o)); };
})();</script>"""


def run_showcase_tests():
    subprocess.run(["./gradlew", ":http4k-storyboard:test", "--tests", "org.http4k.storyboard.showcase.*", "-q"],
                   cwd=ROOT, check=True)


def frame_index(report, title):
    tiles = re.split(r'(?=class="thumb-tile" data-index=)', report)[1:]
    matches = [re.match(r'class="thumb-tile" data-index="(\d+)"', tile).group(1)
               for tile in tiles
               if title in (html.unescape(label) for label in
                            re.findall(r'class="thumb-(?:label|title|caption)[^"]*"[^>]*>([^<]*)', tile[:1500]))]
    if not matches:
        sys.exit(f"no frame titled {title!r}")
    return matches[0]


def select(report, mode, title):
    click = f"document.querySelector('.thumb-tile[data-index=\"{frame_index(report, title)}\"]').click();" if title else ""
    script = (f"<script>(function () {{ var r = document.getElementById('mode-{mode}'); r.checked = true;"
              f" r.dispatchEvent(new Event('change', {{bubbles: true}})); {click} }})();</script>")
    return report.replace("</head>", INSTANT_SCROLL + "</head>", 1).replace("</body>", script + "</body>", 1)


def shoot(work, out, key, test_class, mode, title):
    page = work / f"{key}.html"
    png = work / f"{key}.png"
    page.write_text(select((REPORTS / test_class / REPORT).read_text(encoding="utf-8"), mode, title), encoding="utf-8")
    subprocess.run([CHROME, "--headless=new", "--disable-gpu", "--hide-scrollbars", "--window-size=1440,900",
                    "--virtual-time-budget=10000", f"--screenshot={png}", page.as_uri()],
                   stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, check=True)
    subprocess.run(["cwebp", "-quiet", "-q", "82", str(png), "-o", str(out / f"storyboard-{key}.webp")], check=True)
    print(out / f"storyboard-{key}.webp")


def main():
    if len(sys.argv) != 2:
        sys.exit(f"Usage: {sys.argv[0]} <output-dir>")
    out = pathlib.Path(sys.argv[1]).resolve()
    out.mkdir(parents=True, exist_ok=True)
    run_showcase_tests()
    with tempfile.TemporaryDirectory() as work:
        for shot in SHOTS:
            shoot(pathlib.Path(work), out, *shot)


if __name__ == "__main__":
    main()
