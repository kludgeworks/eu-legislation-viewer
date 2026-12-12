// SPDX-License-Identifier: MIT
// @ts-check
/**
 * @file The words that the scripts of a page say, in the language of the reader.
 *
 * The HTML of a legal text is stored one time for all readers. Thus it has no words of the viewer:
 * it has data. The head of each page lists the words, one `meta` for each message, with the name
 * `words:` and the key of the message (site/SiteDocument.kt). A message has a slot of the form `{name}`
 * for each value.
 *
 * `<viewer-says>` shows a message in the text. Its `data-key` is the key of the message, and each
 * other `data-` attribute is a value. For example, `<viewer-says data-key="fold.rows"
 * data-rows="12">` shows "Rows that are the same in the two texts: 12".
 *
 * An element with `data-says-alt` gets its alternative text from the message with that key. For
 * example, `<img data-says-alt="image.techDesign">` gets "Technical diagram". The script does this
 * when the page loads and after each htmx swap.
 *
 * The stylesheet of the legal text shows the word for an image that the viewer does not have. This
 * script gives it the word in `--word-image`.
 *
 * Another page script imports `say` from this one. The import map of the page gives the URL.
 */

/**
 * Resolves message `key` from `<meta name="words:...">` without static key narrowing; used
 * internally for server-rendered `data-*` attributes checked by `@PropertyKey`.
 *
 * @param {string} key
 * @param {Record<string, string | undefined>} [values]
 * @returns {string}
 */
const format = (key, values = {}) => {
  const listed = document.querySelector(`meta[name="words:${key}"]`);
  const message = listed instanceof HTMLMetaElement ? listed.content : key;
  return message.replaceAll(/\{(\w+)\}/g, (slot, name) => values[name] ?? slot);
};

/**
 * Returns the message `key` in words, with each slot `{name}` replaced by the value of that name.
 * A slot without a value stays as it is. A key that the page does not list is returned as it is.
 *
 * @param {ScriptKey} key
 * @param {Record<string, string | undefined>} [values]
 * @returns {string}
 */
export const say = (key, values = {}) => format(key, values);

/**
 * Custom element that shows a message in the language of the reader.
 */
export class ViewerSays extends HTMLElement {
  connectedCallback() {
    this.textContent = format(this.dataset.key ?? "", this.dataset);
  }
}

/**
 * Gives each element in `root` that has `data-says-alt` its alternative text.
 *
 * @param {ParentNode} root
 */
export const describe = (root) => {
  for (const each of root.querySelectorAll("[data-says-alt]")) {
    if (each instanceof HTMLElement && each.dataset.saysAlt) {
      each.setAttribute("alt", format(each.dataset.saysAlt));
    }
  }
};

if (!customElements.get("viewer-says")) {
  customElements.define("viewer-says", ViewerSays);
}

document.documentElement.style.setProperty(
  "--word-image",
  JSON.stringify(say("image")),
);
document.addEventListener("DOMContentLoaded", () => {
  describe(document);
});
document.addEventListener("htmx:after:swap", () => {
  describe(document);
});
describe(document);
