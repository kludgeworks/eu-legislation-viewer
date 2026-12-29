// SPDX-License-Identifier: MIT
// @ts-check

import { beforeEach, expect, test, vi } from "vitest";
import { keepBelowNotice, start } from "../../main/resources/static/js/act-steps.js";

/** @param {string} selector */
const element = (selector) => {
  const found = document.querySelector(selector);
  if (!(found instanceof HTMLElement)) throw new Error(`No ${selector}`);
  return found;
};

const status = () => element("[data-step-at]");
const previous = () => element("[data-step-previous]");
const next = () => element("[data-step-next]");
const sign = (/** @type {number} */ step) => element(`[data-step="${step}"]`);

let offset = 0;

/** @param {number} top */
const scrollTo = async (top) => {
  offset = top;
  window.dispatchEvent(new Event("scroll"));
  await new Promise((done) => requestAnimationFrame(() => done(null)));
};

beforeEach(() => {
  document.head.innerHTML = `<meta name="words:act.step" content="Change {step} of {count}">`;
  document.body.innerHTML = `
    <p class="which">
      <span data-steps data-count="3">
        <a class="count" href="#change-2">3 changes</a>
        <span data-step-at hidden></span>
        <button type="button" data-step-previous hidden>Previous</button>
        <button type="button" data-step-next hidden>Next</button>
      </span>
    </p>
    <div id="change-1"><a class="act-sign other" href="#">2019/413</a></div>
    <div id="change-2"><a class="act-sign" data-step="1" href="#">2026/449</a></div>
    <div id="change-3"><a class="act-sign" data-step="2" href="#">2026/449</a></div>
    <div id="change-4"><a class="act-sign" data-step="3" href="#">2026/449</a></div>`;
  offset = 0;
  Object.defineProperty(window, "scrollY", { configurable: true, get: () => offset });
  Object.defineProperty(document, "scrollingElement", {
    configurable: true,
    value: { scrollHeight: 1600, clientHeight: 600 },
  });
  vi.spyOn(window, "scrollBy").mockImplementation((/** @type {ScrollToOptions | number} */ options, y) => {
    offset += typeof options === "number" ? y : (options.top ?? 0);
  });
  element(".which").getBoundingClientRect = () => new DOMRect(0, Math.max(100 - offset, 0), 400, 40);
  for (const step of [1, 2, 3]) {
    sign(step).getBoundingClientRect = () => new DOMRect(0, 100 + 200 * step - offset, 40, 20);
  }
});

test("shows the number of changes before reaching the first", () => {
  start(document);
  expect(element(".count").hidden).toBe(true);
  expect(status().hidden).toBe(false);
  expect(status().textContent).toBe("3 changes");
  expect(previous().hidden).toBe(false);
  expect(previous().getAttribute("aria-disabled")).toBe("true");
  expect(next().getAttribute("aria-disabled")).toBe("false");
  expect(document.querySelector(".act-sign[aria-current]")).toBeNull();
});

test("steps through the changes that count and leaves focus on the button", () => {
  start(document);
  next().focus();
  next().click();
  expect(document.activeElement).toBe(next());
  expect(sign(1).getAttribute("aria-current")).toBe("true");
  expect(status().textContent).toBe("Change 1 of 3");
  expect(previous().getAttribute("aria-disabled")).toBe("true");

  next().click();
  expect(sign(1).hasAttribute("aria-current")).toBe(false);
  expect(sign(2).getAttribute("aria-current")).toBe("true");
  expect(status().textContent).toBe("Change 2 of 3");
  expect(previous().getAttribute("aria-disabled")).toBe("false");

  next().click();
  expect(document.activeElement).toBe(next());
  expect(status().textContent).toBe("Change 3 of 3");
  expect(next().getAttribute("aria-disabled")).toBe("true");

  previous().focus();
  previous().click();
  expect(document.activeElement).toBe(previous());
  expect(status().textContent).toBe("Change 2 of 3");
});

test("keeps both buttons in the order of the keyboard at the first and the last change", () => {
  start(document);
  next().click();
  expect(previous().getAttribute("aria-disabled")).toBe("true");
  expect(previous().hasAttribute("disabled")).toBe(false);
  next().click();
  next().click();
  next().focus();
  next().click();
  expect(next().hasAttribute("disabled")).toBe(false);
  expect(document.activeElement).toBe(next());
  expect(status().textContent).toBe("Change 3 of 3");
  expect(window.scrollBy).toHaveBeenCalledTimes(3);
});

test("steps only through the changes that count", () => {
  start(document);
  next().click();
  expect(element(".act-sign.other").hasAttribute("aria-current")).toBe(false);
  expect(sign(1).classList.contains("stepped")).toBe(true);
  next().click();
  expect(sign(1).classList.contains("stepped")).toBe(false);
  expect(sign(2).classList.contains("stepped")).toBe(true);
});

test("follows the reading line from before the first change to below the last", async () => {
  start(document);
  await scrollTo(300);
  expect(status().textContent).toBe("Change 1 of 3");
  await scrollTo(1000);
  expect(status().textContent).toBe("Change 3 of 3");
  expect(next().getAttribute("aria-disabled")).toBe("true");
  await scrollTo(0);
  expect(status().textContent).toBe("3 changes");
  expect(previous().getAttribute("aria-disabled")).toBe("true");
});

test("steps to each change also where the scroll stops at the end of the document", () => {
  Object.defineProperty(document, "scrollingElement", {
    configurable: true,
    value: { scrollHeight: 1000, clientHeight: 600 },
  });
  vi.spyOn(window, "scrollBy").mockImplementation((/** @type {ScrollToOptions | number} */ options, y) => {
    offset = Math.min(Math.max(offset + (typeof options === "number" ? y : (options.top ?? 0)), 0), 400);
  });
  start(document);
  next().click();
  expect(status().textContent).toBe("Change 1 of 3");
  next().click();
  expect(status().textContent).toBe("Change 2 of 3");
  next().click();
  expect(status().textContent).toBe("Change 3 of 3");
  previous().click();
  expect(status().textContent).toBe("Change 2 of 3");
});

test("shows the number of changes again when the reader scrolls from the end to the start", async () => {
  Object.defineProperty(document, "scrollingElement", {
    configurable: true,
    value: { scrollHeight: 1000, clientHeight: 600 },
  });
  vi.spyOn(window, "scrollBy").mockImplementation((/** @type {ScrollToOptions | number} */ options, y) => {
    offset = Math.min(Math.max(offset + (typeof options === "number" ? y : (options.top ?? 0)), 0), 400);
  });
  start(document);
  next().click();
  next().click();
  next().click();
  expect(status().textContent).toBe("Change 3 of 3");
  await scrollTo(0);
  expect(status().textContent).toBe("3 changes");
});

test("steps to each change on a page that does not scroll", () => {
  Object.defineProperty(document, "scrollingElement", {
    configurable: true,
    value: { scrollHeight: 600, clientHeight: 600 },
  });
  vi.spyOn(window, "scrollBy").mockImplementation(() => {});
  start(document);
  next().click();
  expect(status().textContent).toBe("Change 1 of 3");
  next().click();
  expect(status().textContent).toBe("Change 2 of 3");
  previous().click();
  expect(status().textContent).toBe("Change 1 of 3");
});

test("starts one time only, also after a swap", () => {
  start(document);
  start(document);
  next().click();
  expect(window.scrollBy).toHaveBeenCalledTimes(1);
  expect(status().textContent).toBe("Change 1 of 3");
});

test("leaves a line without a step as it is", () => {
  document.body.innerHTML = `<p class="which"><span class="count">3 changes</span></p>`;
  start(document);
  expect(element(".count").hidden).toBe(false);
});

test("sticks the line below the notice and the rails below the line, as tall as each is", () => {
  document.body.innerHTML = `
    <div class="site-notice">Unofficial.</div>
    <main><div class="act-page"><p class="which">After 2026/449.</p></div></main>`;
  element(".site-notice").getBoundingClientRect = () => new DOMRect(0, 0, 900, 60);
  element(".which").getBoundingClientRect = () => new DOMRect(0, 60, 900, 72);

  keepBelowNotice(document);

  expect(document.documentElement.style.getPropertyValue("--sticky-top")).toBe("60px");
  expect(element(".act-page").style.getPropertyValue("--which-size")).toBe("72px");
});
