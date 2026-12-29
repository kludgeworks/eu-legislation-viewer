// SPDX-License-Identifier: MIT
// @ts-check
/**
 * @file The step to the previous and the next change on the page of an act (ActControls.kt).
 *
 * The number follows the last sign that has reached the reading line. The buttons scroll that
 * sign to the reading line and keep the focus. Without the script, the number links to the first
 * change and each change that counts links to the next one.
 *
 * The line sticks below the notice of the site, and the rails below the line. Their heights change
 * when the words wrap, so the script measures them. Without the script, act.css gives a height.
 */
import { say } from "./words.js";

/** @param {Element} sign */
const stepOf = (sign) => (sign instanceof HTMLElement ? Number(sign.dataset.step) : Number.NaN);

/**
 * Sets the place where the line sticks to the height of the notice, and the place where the rails
 * stick to the bottom of the line. Measures again when either changes its size.
 *
 * @param {Document} doc
 */
export const keepBelowNotice = (doc) => {
  const notice = doc.querySelector(".site-notice");
  const page = doc.querySelector(".act-page");
  const which = page?.querySelector(".which");
  if (
    !(notice instanceof HTMLElement) ||
    !(page instanceof HTMLElement) ||
    !(which instanceof HTMLElement) ||
    page.dataset.measured !== undefined
  ) {
    return;
  }
  page.dataset.measured = "";
  const measure = () => {
    doc.documentElement.style.setProperty("--sticky-top", `${notice.getBoundingClientRect().height}px`);
    page.style.setProperty("--which-size", `${which.getBoundingClientRect().height}px`);
  };
  measure();
  if (typeof ResizeObserver === "function") {
    const observer = new ResizeObserver(measure);
    observer.observe(notice);
    observer.observe(which);
  } else {
    window.addEventListener("resize", measure);
  }
};

/** @param {ParentNode} root */
export const start = (root) => {
  const which = root.querySelector(".which");
  const steps = which?.querySelector("[data-steps]");
  if (!which || !(steps instanceof HTMLElement) || steps.dataset.started !== undefined) return;
  const signs = [...root.querySelectorAll("a.act-sign[data-step]")]
    .filter((sign) => Number.isFinite(stepOf(sign)))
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
  const last = signs.length - 1;
  let current = -1;
  // The change that a button asked for. At the start or the end of the document the scroll stops
  // before that change reaches the reading line.
  let requested = -1;
  // The scroll position after the last step. A scroll by the reader cancels the step.
  let stepped = window.scrollY;

  /** @param {number} index */
  const show = (index) => {
    if (index !== current) {
      signs[current]?.removeAttribute("aria-current");
      signs[current]?.classList.remove("stepped");
      current = index;
      signs[current]?.setAttribute("aria-current", "true");
      signs[current]?.classList.add("stepped");
    }
    const label = current < 0 ? count.textContent : say("act.step", { step: String(current + 1), count: total });
    if (at.textContent !== label) at.textContent = label;
    // Keep the focus on a button when its step reaches the first or the last change.
    previous.setAttribute("aria-disabled", String(current <= 0));
    next.setAttribute("aria-disabled", String(current === last));
  };

  const follow = () => {
    if (window.scrollY !== stepped) {
      requested = -1;
      stepped = window.scrollY;
    }
    const scroller = document.scrollingElement;
    if (window.scrollY <= 0 || !scroller) {
      show(requested);
      return;
    }
    if (scroller.scrollHeight - scroller.clientHeight - window.scrollY <= 1) {
      show(requested < 0 ? last : requested);
      return;
    }
    requested = -1;
    const gap = Number.parseFloat(getComputedStyle(which).marginBlockEnd) || 0;
    const line = which.getBoundingClientRect().bottom + gap;
    // The browser can round the scroll position to a whole pixel.
    show(signs.findLastIndex((sign) => sign.getBoundingClientRect().top <= line + 1));
  };

  /** @param {number} index */
  const go = (index) => {
    const sign = signs[index];
    if (!sign) return;
    const style = getComputedStyle(which);
    const top = Number.parseFloat(style.insetBlockStart) || 0;
    const gap = Number.parseFloat(style.marginBlockEnd) || 0;
    const line = top + which.getBoundingClientRect().height + gap;
    requested = index;
    window.scrollBy({ top: sign.getBoundingClientRect().top - line, behavior: "instant" });
    stepped = window.scrollY;
    follow();
  };

  let waiting = false;
  const update = () => {
    if (waiting) return;
    waiting = true;
    requestAnimationFrame(() => {
      waiting = false;
      if (steps.isConnected) follow();
    });
  };
  window.addEventListener("scroll", update, { passive: true });
  window.addEventListener("resize", update);
  previous.addEventListener("click", () => {
    if (current > 0) go(current - 1);
  });
  next.addEventListener("click", () => {
    if (current < last) go(current + 1);
  });

  count.hidden = true;
  at.hidden = false;
  previous.hidden = false;
  next.hidden = false;
  follow();
};

document.addEventListener("htmx:after:swap", () => {
  keepBelowNotice(document);
  start(document);
});
keepBelowNotice(document);
start(document);
