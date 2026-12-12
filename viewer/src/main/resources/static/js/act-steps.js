// SPDX-License-Identifier: MIT
// @ts-check
/**
 * @file The step to the previous and the next change on the page of an act (comparison/web/ActControls.kt).
 *
 * Without this script, the line of the page has the number of changes, a link to the first change,
 * and each change that counts has a link to the next one. This script makes the number the step:
 * "Change 1 of 73" with the buttons Previous and Next. A step goes to the sign of the change in the
 * order of the text, gives it the focus, and marks it with `aria-current="step"` and the class
 * `stepped`. When the reader scrolls, the number follows the reader: it stays at the marked sign
 * while that sign is in the window, and it is the last sign above the middle of the window when it
 * is not. While no sign is in the window, for example at the line of the page, the number stays.
 * Previous is not available at the first change, and Next is not available at the last.
 *
 * The page can also get its content later, from htmx (a page that was being prepared), so the
 * script starts again after each swap.
 */
import { say } from "./words.js";

/** @param {Element} sign */
const stepOf = (sign) => (sign instanceof HTMLElement ? Number(sign.dataset.step) : Number.NaN);

/** @param {Element} sign */
const inWindow = (sign) => {
  const box = sign.getBoundingClientRect();
  return box.bottom > 0 && box.top < window.innerHeight;
};

/**
 * Makes the step of the line in `root`, if the line has one and the script has not made it yet.
 *
 * @param {ParentNode} root
 */
export const start = (root) => {
  const steps = root.querySelector("[data-steps]");
  if (!(steps instanceof HTMLElement) || steps.dataset.started !== undefined) return;
  const signs = [...root.querySelectorAll("a.act-sign[data-step]")]
    .filter((sign) => sign instanceof HTMLElement && Number.isFinite(stepOf(sign)))
    .toSorted((one, two) => stepOf(one) - stepOf(two));
  const at = steps.querySelector("[data-step-at]");
  const previous = steps.querySelector("[data-step-previous]");
  const next = steps.querySelector("[data-step-next]");
  const count = steps.querySelector(".count");
  if (
    signs.length === 0 ||
    !(at instanceof HTMLElement) ||
    !(previous instanceof HTMLButtonElement) ||
    !(next instanceof HTMLButtonElement) ||
    !(count instanceof HTMLElement)
  ) {
    return;
  }
  steps.dataset.started = "";
  const total = steps.dataset.count ?? String(signs.length);
  let current = 0;
  /** @type {HTMLElement | null} */
  let marked = null;

  const show = () => {
    at.textContent = say("act.step", { step: String(current + 1), count: total });
    previous.disabled = current === 0;
    next.disabled = current === signs.length - 1;
  };

  /** @param {number} index */
  const go = (index) => {
    const sign = signs[index];
    if (!(sign instanceof HTMLElement)) return;
    for (const each of signs) {
      each.removeAttribute("aria-current");
      each.classList.remove("stepped");
    }
    current = index;
    marked = sign;
    sign.setAttribute("aria-current", "step");
    sign.classList.add("stepped");
    sign.scrollIntoView({ block: "center" });
    show();
    // After the key event of the button: the Enter of a button that moved the focus at once would
    // also reach the sign, a link, and open its change.
    setTimeout(() => sign.focus({ preventScroll: true }));
  };

  /** Sets the number to the marked sign in the window, else to the last sign above the middle. */
  const follow = () => {
    if (marked && inWindow(marked)) return;
    if (!signs.some(inWindow)) return;
    marked = null;
    const middle = window.innerHeight / 2;
    let found = 0;
    signs.forEach((sign, index) => {
      if (sign.getBoundingClientRect().top <= middle) found = index;
    });
    if (found !== current) {
      current = found;
      show();
    }
  };

  let waiting = false;
  window.addEventListener(
    "scroll",
    () => {
      if (waiting) return;
      waiting = true;
      requestAnimationFrame(() => {
        waiting = false;
        if (steps.isConnected) follow();
      });
    },
    { passive: true },
  );
  previous.addEventListener("click", () => go(current - 1));
  next.addEventListener("click", () => go(current + 1));

  count.hidden = true;
  at.hidden = false;
  previous.hidden = false;
  next.hidden = false;
  show();
};

document.addEventListener("htmx:after:swap", () => start(document));
start(document);
