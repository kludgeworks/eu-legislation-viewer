// SPDX-License-Identifier: MIT
// @ts-check
/**
 * @file The contents beside a page of reference, About and the API's documentation
 * (catalogue/web/Handbook.kt).
 *
 * The `<page-contents>` element follows the reader. One IntersectionObserver watches the sections
 * that its links go to. When the reader passes one, the contents mark its entry, open the branches
 * above it, and scroll to keep it in sight.
 *
 * Without the script the contents are plain links.
 */

/** How far from the top of the window, in pixels, a place must be to count as passed. */
export const AT = 140;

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
 * Returns the places that the links of the outline go to, in the order of the page.
 *
 * @param {Element} nav the outline
 * @param {Document} root
 * @returns {Element[]}
 */
export const places = (nav, root) => {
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
 * keep it in sight. It clears the mark of the entry before.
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
  const top =
    link.getBoundingClientRect().top -
    nav.getBoundingClientRect().top +
    nav.scrollTop;
  if (
    top < nav.scrollTop ||
    top + link.offsetHeight > nav.scrollTop + nav.clientHeight
  ) {
    nav.scrollTop = Math.max(top - nav.clientHeight / 3, 0);
  }
};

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
 * documentation (catalogue/web/Handbook.kt). It marks the entry of the section the reader is in.
 * Only the links in the page itself, `#name`, follow the reader.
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
