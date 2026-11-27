// SPDX-License-Identifier: MIT
// @ts-check
/**
 * @file The words that the scripts of a page say, in the language of the reader.
 *
 * The HTML of a legal text is stored one time for all readers. Thus it has no words of the viewer:
 * it has data. The head of each page lists the words, one `meta` for each message, with the name
 * `words:` and the key of the message (layout/page.jte). A message has a slot of the form `{name}`
 * for each value.
 *
 * `<viewer-says>` shows a message in the text. Its `data-key` is the key of the message, and each
 * other `data-` attribute is a value. For example, `<viewer-says data-key="fold.rows"
 * data-rows="12">` shows "Rows that are the same in the two texts: 12".
 *
 * The stylesheet of the legal text shows the word for an image that the viewer does not keep. This
 * script gives it the word in `--word-image`.
 *
 * Another page script imports `say` from this one. The import map of the page gives the URL.
 */

/**
 * Returns the message `key` in words, with each slot `{name}` replaced by the value of that name.
 * A slot without a value stays as it is. A key that the page does not list is returned as it is.
 *
 * @param {string} key
 * @param {Record<string, string | undefined>} [values]
 * @returns {string}
 */
export const say = (key, values = {}) => {
  const listed = document.querySelector(`meta[name="words:${key}"]`);
  const message = listed instanceof HTMLMetaElement ? listed.content : key;
  return message.replaceAll(/\{(\w+)\}/g, (slot, name) => values[name] ?? slot);
};

/**
 * Custom element that shows a message in the language of the reader.
 */
export class ViewerSays extends HTMLElement {
  connectedCallback() {
    this.textContent = say(this.dataset.key ?? "", this.dataset);
  }
}

if (!customElements.get("viewer-says")) {
  customElements.define("viewer-says", ViewerSays);
}

document.documentElement.style.setProperty("--word-image", JSON.stringify(say("image")));
