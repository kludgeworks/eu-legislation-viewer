// SPDX-License-Identifier: MIT
// @ts-check

import { beforeEach, expect, test } from "vitest";
import { start } from "../../main/resources/static/js/act-steps.js";

/** Writes a line with three changes that count and one that does not, in the order of the text. */
const page = () => {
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
};

/** @param {string} selector */
const element = (selector) => {
  const found = document.querySelector(selector);
  if (!(found instanceof HTMLElement)) throw new Error(`No ${selector}`);
  return found;
};

beforeEach(page);

test("makes the number the step at the first change", () => {
  start(document);
  expect(element(".count").hidden).toBe(true);
  expect(element("[data-step-at]").hidden).toBe(false);
  expect(element("[data-step-at]").textContent).toBe("Change 1 of 3");
  expect(element("[data-step-previous]").hidden).toBe(false);
  expect(element("[data-step-previous]")).toHaveProperty("disabled", true);
  expect(element("[data-step-next]")).toHaveProperty("disabled", false);
});

/** Waits for the focus, which moves after the event of the button. */
const focused = () => new Promise((done) => setTimeout(done));

test("steps through the changes that count, with the focus and the mark, to the last", async () => {
  start(document);
  element("[data-step-next]").click();
  await focused();
  expect(document.activeElement).toBe(element("#change-3 a"));
  expect(element("#change-3 a").getAttribute("aria-current")).toBe("step");
  expect(element("[data-step-at]").textContent).toBe("Change 2 of 3");
  expect(element("[data-step-previous]")).toHaveProperty("disabled", false);

  element("[data-step-next]").click();
  await focused();
  expect(document.activeElement).toBe(element("#change-4 a"));
  expect(element("#change-3 a").hasAttribute("aria-current")).toBe(false);
  expect(element("[data-step-at]").textContent).toBe("Change 3 of 3");
  expect(element("[data-step-next]")).toHaveProperty("disabled", true);

  element("[data-step-previous]").click();
  await focused();
  expect(document.activeElement).toBe(element("#change-3 a"));
  expect(element("[data-step-at]").textContent).toBe("Change 2 of 3");
});

test("starts one time only, also after a swap", () => {
  start(document);
  start(document);
  element("[data-step-next]").click();
  expect(element("[data-step-at]").textContent).toBe("Change 2 of 3");
});

test("leaves a line without a step as it is", () => {
  document.body.innerHTML = `<p class="which"><span class="count">3 changes</span></p>`;
  start(document);
  expect(element(".count").hidden).toBe(false);
});
