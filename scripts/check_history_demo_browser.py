"""Exercise the offline demo and compact landscape layout in isolated Chromium."""

import argparse
import json
import re
from pathlib import Path

from playwright.sync_api import sync_playwright


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--html", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    errors, requests = [], []
    with sync_playwright() as playwright:
        browser = playwright.chromium.launch(headless=True, args=["--no-sandbox"])
        context = browser.new_context(viewport={"width": 760, "height": 400}, device_scale_factor=1)
        context.route("**/*", lambda route: route.abort())
        page = context.new_page()
        page.on("pageerror", lambda error: errors.append(str(error)))
        page.on("request", lambda request: requests.append(request.url))
        page.set_content(args.html.read_text(encoding="utf-8"), wait_until="load")

        def control_positions():
            return page.locator(".navigation button").evaluate_all("""es => es.map(e => {
                const box=e.getBoundingClientRect(), icon=e.querySelector('svg');
                let content;
                if(icon) content=icon.getBoundingClientRect();
                else {const r=document.createRange();r.selectNodeContents(e);content=r.getBoundingClientRect();}
                return {id:e.id,x:box.x,y:box.y,width:box.width,height:box.height,
                    dx:content.x+content.width/2-box.x-box.width/2,
                    dy:content.y+content.height/2-box.y-box.height/2};
            })""")

        def check_control_alignment():
            positions=control_positions()
            assert max(b["y"] for b in positions)-min(b["y"] for b in positions) < 1
            assert max(b["height"] for b in positions)-min(b["height"] for b in positions) < 1
            assert all(abs(b["dx"]) < 1 and abs(b["dy"]) < 1 for b in positions), positions
            return positions

        def check_time_labels():
            labels=page.locator("#chart > text").evaluate_all("""es => {
                const lastY=Math.max(...es.map(e=>Number(e.getAttribute('y'))));
                return es.filter(e=>Number(e.getAttribute('y'))===lastY).map(e=>{
                    const b=e.getBBox();return {x:b.x,width:b.width};
                }).sort((a,b)=>a.x-b.x);
            }""")
            chart_width=page.locator("#chart").evaluate("e=>e.viewBox.baseVal.width")
            assert all(b["x"] >= -1 and b["x"]+b["width"] <= chart_width+1 for b in labels)
            assert all(a["x"]+a["width"]+4 <= b["x"] for a,b in zip(labels,labels[1:])), labels

        def choose_range(value):
            page.locator("#range-picker").select_option(value)

        def chart_tap(time):
            point = page.locator("#chart").evaluate("""(e,t) => {
                const r=e.getBoundingClientRect(),v=e.viewBox.baseVal;
                const x=69+(t-windowStart)/(windowEnd-windowStart)*(v.width-75);
                return {x:r.left+x/v.width*r.width,y:r.top+40};
            }""", time)
            page.mouse.click(point["x"], point["y"])

        assert page.locator("#duration").inner_text() == "40m"
        assert page.locator("#awake-total").inner_text() == "4h 12m"
        assert page.locator("#chart").bounding_box()["height"] <= 205
        assert page.locator("#chart").bounding_box()["y"] + page.locator("#chart").bounding_box()["height"] < 320
        assert page.locator("#chart circle, #chart [stroke-dasharray]").count() == 0
        assert all(label in page.locator("#chart").text_content() for label in ["Power", "Dock", "Lid open"])
        assert "Green = awake" in page.locator(".legend").inner_text()
        assert "Blue = standby" in page.locator(".legend").inner_text()
        page.screenshot(path=str(args.output / "thor-landscape.png"), full_page=True)
        chart_tap(6 * 1440 + 419)
        assert page.locator("#duration").inner_text() == "2m"
        chart_tap(6 * 1440 + 1110)
        assert "18:00–20:00" in page.locator("#selection-title").inner_text()
        start_battery, end_battery = [float(v) for v in re.findall(r"[0-9.]+", page.locator("#battery-range").inner_text())]
        assert end_battery > start_battery
        assert "Docked" in page.locator("#selection-context").inner_text()
        controls_before=check_control_alignment()
        page.locator("#zoom").click()
        controls_after=check_control_alignment()
        assert [(b["x"],b["y"],b["width"],b["height"]) for b in controls_before] == [
            (b["x"],b["y"],b["width"],b["height"]) for b in controls_after
        ], "Navigation moved when the zoom label changed"
        assert page.evaluate("windowEnd - windowStart") == 180
        page.locator("#zoom").click()
        choose_range("week")
        assert page.locator("#range-picker").input_value() == "week"
        assert page.locator("#awake-total").inner_text() != "4h 12m"
        # Every day must have a different usage schedule, rather than a repeated template.
        schedules = page.evaluate("configs.map(c=>JSON.stringify(c.awake))")
        assert len(set(schedules)) == 7
        chart_tap(2 * 1440 + 650)
        assert page.locator("#selection-title").inner_text().startswith("Unknown")
        assert "not assigned" in page.locator("#selection-context").inner_text()
        page.locator("#zoom").click()
        gap = page.locator("#chart [data-gap]").evaluate("e => [e.x.baseVal.value, e.width.baseVal.value]")
        for line in page.locator("#chart [data-battery-segment]").evaluate_all("es => es.map(e => e.getAttribute('d'))"):
            coords = [float(v) for v in re.findall(r"-?[0-9.]+", line)]
            assert not (coords[0] < sum(gap) and coords[2] > gap[0])
        assert page.locator("#range-picker option").all_text_contents() == ["Last 24 hours", "Last 7 days"]
        assert page.locator("dialog, input[type=date]").count() == 0
        choose_range("day")
        assert page.locator("#awake-total").inner_text() == "4h 12m"
        page.locator("#reset").click()
        assert page.locator("#duration").inner_text() == "40m"
        assert page.locator("#statistics, details").count() == 0
        assert page.locator(".navigation #zoom").count() == 1
        page.locator("#chart").focus()
        page.keyboard.press("ArrowRight")
        assert page.locator("#selection-title").inner_text().startswith("Standby")
        page.keyboard.press("Enter")
        assert page.locator("#zoom").inner_text() == "Reset zoom"
        page.locator("#reset").click()
        choose_range("week")
        page.screenshot(path=str(args.output / "thor-week.png"), full_page=True)
        for width, height in [(320, 640), (393, 720), (720, 360), (960, 480), (1080, 540)]:
            page.set_viewport_size({"width": width, "height": height})
            page.wait_for_timeout(100)
            assert page.evaluate("document.documentElement.scrollWidth <= innerWidth")
            check_control_alignment()
            check_time_labels()
            if width > height:
                assert page.locator("#chart").bounding_box()["height"] <= 205
            page.screenshot(path=str(args.output / f"viewport-{width}.png"), full_page=True)
        page.set_viewport_size({"width": 320, "height": 640})
        page.evaluate("document.body.style.fontSize='18px'")
        page.locator("#zoom").click()
        check_control_alignment()
        check_time_labels()
        assert page.evaluate("document.documentElement.scrollWidth <= innerWidth")
        page.screenshot(path=str(args.output / "larger-text.png"), full_page=True)
        assert not errors, errors
        assert not requests, requests
        browser.close()
    (args.output / "results.json").write_text(json.dumps({"passed": True, "page_errors": errors, "network_requests": requests}, indent=2))
    print("PASS: compact landscape, solid trend, always-visible context, varied week, range picker, gap, selection, keyboard and offline responsiveness")


if __name__ == "__main__":
    main()
