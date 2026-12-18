// SPDX-License-Identifier: MIT
// @ts-check
/**
 * @file The outline beside the text of an act, in Read and in Compare (catalogue/web/TextReady.kt,
 * comparison/web/Differences.kt and the other views).
 *
 * The `<act-outline>` element follows the reader. One IntersectionObserver watches the places the
 * outline leads to: the occurrences its links go to in Read, and every difference in Compare. When the
 * reader passes one, the outline marks the entry for the subdivision in view, opens the branches above
 * it, and scrolls itself to keep it in sight. Its head says where the reader is: in Compare
 * "Difference 663 of 1,828 · Annex IV", with ↑ and ↓ links to the difference before and after; in
 * Read the section in view.
 *
 * Without the script the outline is plain links, and its head shows the number of differences
 * (Compare) or nothing (Read).
 *
 * In Compare its button collapses the outline to a rail of the subdivisions and their counts. The
 * browser of the reader remembers the choice in `localStorage`.
 *
 * The `<page-contents>` element follows the reader in the same way beside a page of reference,
 * About and the API's documentation.
 */

import { say } from "./words.js";

/** The localStorage key that remembers if the outline is a rail. */
export const RAIL = "outline-rail";

/** How far from the top of the window, in pixels, a place must be to count as passed. */
export const AT = 140;

/**
 * Formats a number in the language of the page, for example 1,828 in English.
 *
 * @param {number} n
 * @returns {string}
 */
export const format = (n) =>
  n.toLocaleString(document.documentElement.lang || "en");

/**
 * Returns true if the reader collapsed the outline to a rail before. It returns false if the
 * browser does not let the page read its storage.
 *
 * @param {Pick<Storage, "getItem">} storage
 * @returns {boolean}
 */
export const remembered = (storage) => {
  try {
    return storage.getItem(RAIL) === "true";
  } catch {
    return false;
  }
};

/**
 * Collapses the outline to a rail, or expands it, and labels its button to match.
 *
 * @param {Element} nav the outline
 * @param {boolean} on true to collapse it to a rail
 */
export const rail = (nav, on) => {
  nav.classList.toggle("rail", on);
  const button = nav.querySelector(".outline-rail");
  if (button instanceof HTMLElement) {
    button.setAttribute("aria-pressed", String(on));
    const label = say(on ? "outline.expand" : "outline.rail.collapse");
    button.setAttribute("aria-label", label);
    button.title = label;
    button.textContent = on ? "⇥" : "⇤";
  }
};

/**
 * Returns the name of the subdivision that contains a difference. The subdivision is the last top entry of the
 * outline whose first difference is at or before the difference. It returns an empty string if
 * there is no such entry.
 *
 * @param {Element} nav the outline
 * @param {number} number the number of the difference
 * @returns {string}
 */
export const subdivision = (nav, number) => {
  let found = "";
  for (const entry of nav.querySelectorAll(":scope > ul > li")) {
    const link = entry.querySelector("a.has");
    const first =
      link &&
      Number((link.getAttribute("href") ?? "").replace("#difference-", ""));
    if (link && first && first <= number) {
      found = (link.querySelector("span")?.textContent ?? "").trim();
    }
  }
  return found;
};

/**
 * Returns the links of the outline's tree that go to a place in the page, in the outline's order.
 *
 * @param {Element} nav the outline
 * @returns {HTMLAnchorElement[]}
 */
const links = (nav) =>
  [...nav.querySelectorAll("ul a[href^='#']")].filter(
    /**
     * @param {Element} link
     * @returns {link is HTMLAnchorElement}
     */
    (link) => link instanceof HTMLAnchorElement && link.hash.length > 1,
  );

/**
 * Returns the places the outline follows, in the order of the page: every difference in Compare
 * (an outline with counts), the occurrences the outline links to in Read.
 *
 * @param {Element} nav the outline
 * @param {Document} root
 * @returns {Element[]}
 */
export const places = (nav, root) => {
  if (nav.classList.contains("counted")) {
    return [...root.querySelectorAll("[id^='difference-']")];
  }
  const found = new Set();
  for (const link of links(nav)) {
    const place = root.getElementById(decodeURIComponent(link.hash.slice(1)));
    if (place) {
      found.add(place);
    }
  }
  return [...found].toSorted((a, b) =>
    a.compareDocumentPosition(b) & Node.DOCUMENT_POSITION_FOLLOWING ? -1 : 1,
  );
};

/**
 * Returns the index of the last place whose top the reader scrolled past, or -1 if there is none.
 * The places are in the order of the page, so their tops only go down.
 *
 * At the end of the page, the places below the line can never reach it. There the reader has
 * passed every place whose top is in the window.
 *
 * @param {Element[]} ordered
 * @param {boolean} [end] true if the reader is at the end of the page
 * @returns {number}
 */
export const passed = (ordered, end = atEnd()) => {
  const line = end ? window.innerHeight : AT;
  let low = 0;
  let high = ordered.length - 1;
  let found = -1;
  while (low <= high) {
    const middle = (low + high) >> 1;
    const place = ordered[middle];
    if (place && place.getBoundingClientRect().top <= line) {
      found = middle;
      low = middle + 1;
    } else {
      high = middle - 1;
    }
  }
  return found;
};

/**
 * Returns true if the reader scrolled to the end of the page, and the page is longer than the
 * window.
 *
 * @returns {boolean}
 */
const atEnd = () => {
  const page = document.documentElement;
  return (
    window.scrollY > 0 &&
    window.innerHeight + window.scrollY >= page.scrollHeight - 2
  );
};

/**
 * Returns the entry of the outline for the subdivision the reader is in: the link to the latest place at
 * or before the place passed, the deepest one if several go there. It returns null if the reader
 * has passed none.
 *
 * @param {Element} nav the outline
 * @param {Document} root
 * @param {Element[]} ordered the places, in the order of the page
 * @param {number} index the index of the place passed, or -1
 * @returns {HTMLAnchorElement | null}
 */
export const entry = (nav, root, ordered, index) => {
  if (index < 0) {
    return null;
  }
  const at = new Map(ordered.map((place, i) => [place, i]));
  let found = null;
  let best = -1;
  for (const link of links(nav)) {
    const place = root.getElementById(decodeURIComponent(link.hash.slice(1)));
    const i = place ? at.get(place) : undefined;
    if (i !== undefined && i <= index && i >= best) {
      found = link;
      best = i;
    }
  }
  return found;
};

/**
 * Marks `link` as the subdivision in view: it opens the branches above it, and scrolls the outline to
 * keep it in sight below the outline's head, which stays at its top. It clears the mark of the
 * entry before.
 *
 * @param {HTMLElement} nav the outline
 * @param {HTMLAnchorElement | null} link
 */
export const mark = (nav, link) => {
  const before = nav.querySelector("a[aria-current='location']");
  if (before === link) {
    return;
  }
  before?.removeAttribute("aria-current");
  if (!link) {
    return;
  }
  link.setAttribute("aria-current", "location");
  // The fold of the link's own subdivisions is after the link, and the folds of its parents are above it.
  if (link.nextElementSibling instanceof HTMLDetailsElement) {
    link.nextElementSibling.open = true;
  }
  for (let up = link.parentElement; up && up !== nav; up = up.parentElement) {
    if (up instanceof HTMLDetailsElement) {
      up.open = true;
    }
  }
  const head = nav.querySelector(".outline-top");
  const covered = head instanceof HTMLElement ? head.offsetHeight : 0;
  const top =
    link.getBoundingClientRect().top -
    nav.getBoundingClientRect().top +
    nav.scrollTop;
  if (
    top < nav.scrollTop + covered ||
    top + link.offsetHeight > nav.scrollTop + nav.clientHeight
  ) {
    nav.scrollTop = Math.max(
      top - covered - (nav.clientHeight - covered) / 3,
      0,
    );
  }
};

/**
 * Marks the rail entry of the subdivision that the difference `number` is in: the last entry whose first
 * difference is at or before it. Before the first difference, it marks none.
 *
 * @param {Element} nav the outline
 * @param {number} number the number of the difference, or 0
 */
export const railed = (nav, number) => {
  let on = null;
  for (const link of nav.querySelectorAll(".rail-map a[data-first]")) {
    if (
      link instanceof HTMLElement &&
      Number(link.dataset.first) <= number &&
      number > 0
    ) {
      on = link;
    }
  }
  for (const link of nav.querySelectorAll(".rail-map a")) {
    link.classList.toggle("on", link === on);
  }
};

/**
 * Updates the head of a comparison's outline to the difference the reader is at, `number`, and its
 * ↑ and ↓ links to the differences before and after. Before the first, it counts them.
 *
 * @param {Element} nav the outline
 * @param {number} number the number of the difference, or 0
 */
const counting = (nav, number) => {
  const line = nav.querySelector(".outline-follow");
  const where = line?.querySelector(".where");
  const up = line?.querySelector(".up");
  const down = line?.querySelector(".down");
  if (
    !(line instanceof HTMLElement) ||
    !where ||
    !(up instanceof HTMLAnchorElement) ||
    !(down instanceof HTMLAnchorElement)
  ) {
    return;
  }
  const total = Number(line.dataset.total);
  railed(nav, number);
  // The page counts the differences in words. The script keeps them, to show them again.
  line.dataset.count ??= where.textContent ?? "";
  if (number === 0) {
    where.textContent = line.dataset.count;
    up.setAttribute("aria-disabled", "true");
    down.href = "#difference-1";
    down.removeAttribute("aria-disabled");
    return;
  }
  const inSubdivision = subdivision(nav, number);
  where.textContent = say(inSubdivision ? "outline.at.in" : "outline.at", {
    number: format(number),
    total: format(total),
    subdivision: inSubdivision,
  });
  up.href = `#difference-${Math.max(number - 1, 1)}`;
  up.toggleAttribute("aria-disabled", number <= 1);
  down.href = `#difference-${Math.min(number + 1, total)}`;
  down.toggleAttribute("aria-disabled", number >= total);
};

/**
 * Returns the name of an entry of the outline, as a reader sees it. It leaves out the words that
 * only a screen reader gets, such as the words of a dot (js/divergence-notes.js).
 *
 * @param {Element} link
 * @returns {string}
 */
const named = (link) => {
  const seen = /** @type {Element} */ (link.cloneNode(true));
  for (const hidden of seen.querySelectorAll(".visually-hidden")) {
    hidden.remove();
  }
  return seen.textContent?.trim() ?? "";
};

/**
 * Updates the outline in `root` to where the reader is: it marks the subdivision in view, and says in its
 * head where the reader is. It does nothing if `root` has no outline.
 *
 * @param {Document} root
 * @param {Element[]} [ordered] the places the outline follows, if they are known
 */
export const follow = (root, ordered) => {
  const nav = root.querySelector("nav.outline");
  if (!(nav instanceof HTMLElement)) {
    return;
  }
  const all = ordered ?? places(nav, root);
  const index = passed(all);
  const link = entry(nav, root, all, index);
  mark(nav, link);
  if (nav.classList.contains("counted")) {
    counting(nav, Number(all[index]?.id.replace("difference-", "") ?? 0));
    return;
  }
  const line = nav.querySelector(".outline-follow");
  const where = line?.querySelector(".where");
  if (line instanceof HTMLElement && where) {
    where.textContent = link ? named(link) : "";
    line.hidden = !link;
  }
};

/**
 * Custom element for the outline beside an act's text. It follows the reader, and in Compare it
 * collapses to a rail.
 */
export class ActOutline extends HTMLElement {
  /** @type {IntersectionObserver | null} */
  #observer = null;
  /** @type {Element[]} */
  #places = [];
  /** @type {MutationObserver | null} */
  #waiting = null;

  connectedCallback() {
    // The outline can connect before its nav is parsed. Then it waits for the nav.
    if (!this.#start()) {
      this.#waiting = new MutationObserver(() => {
        if (this.#start()) {
          this.#waiting?.disconnect();
          this.#waiting = null;
        }
      });
      this.#waiting.observe(this, { childList: true });
    }
    // The text of Read loads after the outline, and a fold adds occurrences when it opens.
    document.addEventListener("htmx:after:swap", this.#watch);
    window.addEventListener("scrollend", this.#update);
    this.addEventListener("click", this.#onClick);
  }

  /**
   * Starts to follow the reader, once the nav is there. Returns false if it is not yet.
   *
   * @returns {boolean}
   */
  #start() {
    const nav = this.querySelector("nav.outline");
    if (!nav) {
      return false;
    }
    if (nav.classList.contains("counted")) {
      rail(nav, remembered(localStorage));
    }
    this.#watch();
    return true;
  }

  disconnectedCallback() {
    this.#waiting?.disconnect();
    this.#waiting = null;
    this.#observer?.disconnect();
    this.#observer = null;
    document.removeEventListener("htmx:after:swap", this.#watch);
    window.removeEventListener("scrollend", this.#update);
    this.removeEventListener("click", this.#onClick);
  }

  /** Watches the places the outline follows, as the page has them now. */
  #watch = () => {
    const nav = this.querySelector("nav.outline");
    if (!nav || !this.isConnected) {
      return;
    }
    this.#observer?.disconnect();
    this.#places = places(nav, document);
    if (typeof IntersectionObserver === "function") {
      // A place crosses the line the reader is at, AT pixels from the top of the window.
      this.#observer = new IntersectionObserver(this.#update, {
        rootMargin: `-${AT}px 0px -50% 0px`,
      });
      for (const place of this.#places) {
        this.#observer.observe(place);
      }
    }
    this.#update();
  };

  #update = () => {
    if (this.isConnected) {
      follow(document, this.#places);
    }
  };

  /**
   * @param {MouseEvent} event
   */
  #onClick = (event) => {
    const button =
      event.target instanceof Element
        ? event.target.closest(".outline-rail")
        : null;
    const nav = this.querySelector("nav.outline.counted");
    if (!button || !nav) {
      return;
    }
    const on = !nav.classList.contains("rail");
    rail(nav, on);
    try {
      localStorage.setItem(RAIL, String(on));
    } catch {
      // The browser does not let the page keep it. The choice holds for this page only.
    }
  };
}

if (!customElements.get("act-outline")) {
  customElements.define("act-outline", ActOutline);
}

/**
 * Marks the entry of a page's contents for the section the reader is in: the last place in the page
 * that its links go to and that the reader passed. Before the first, the reader is in the first.
 *
 * @param {HTMLElement} nav the contents
 * @param {Document} root
 * @param {Element[]} [ordered] the places the contents go to, if they are known
 */
export const locate = (nav, root, ordered) => {
  const all = ordered ?? places(nav, root);
  mark(
    nav,
    entry(nav, root, all, all.length > 0 ? Math.max(passed(all), 0) : -1),
  );
};

/**
 * Custom element for the contents beside a page of reference, for example About and the API's
 * documentation (catalogue/web/Handbook.kt). It marks the entry of the section the reader is in, as
 * the outline of an act does. Only the links in the page itself, `#name`, follow the reader.
 */
export class PageContents extends HTMLElement {
  /** @type {IntersectionObserver | null} */
  #observer = null;
  /** @type {Element[]} */
  #places = [];

  connectedCallback() {
    const nav = this.querySelector("nav");
    if (!nav) {
      return;
    }
    this.#places = places(nav, document);
    if (typeof IntersectionObserver === "function") {
      this.#observer = new IntersectionObserver(this.#update, {
        rootMargin: `-${AT}px 0px -50% 0px`,
      });
      for (const place of this.#places) {
        this.#observer.observe(place);
      }
    }
    window.addEventListener("scrollend", this.#update);
    this.#update();
  }

  disconnectedCallback() {
    this.#observer?.disconnect();
    this.#observer = null;
    window.removeEventListener("scrollend", this.#update);
  }

  #update = () => {
    const nav = this.querySelector("nav");
    if (nav && this.isConnected) {
      locate(nav, document, this.#places);
    }
  };
}

if (!customElements.get("page-contents")) {
  customElements.define("page-contents", PageContents);
}
