// SPDX-License-Identifier: MIT
// @ts-check
/**
 * @file The tags of the text of a version on the Read page, the <text-tag> of the legal text.
 *
 * The hover text of each `<text-tag>` says what happened, which act did it and when that act
 * applies: "Replaced by 2026/449 · applies from 1 October 2026 · Article 2 of 2026/449". A click
 * on a tag, or Enter, opens the history of the provision of the tag, under the provision: the
 * acts that changed it. A second click closes it. The tag of a deleted provision that the text
 * keeps opens the history of that provision below its block, not the history of the provision
 * around it. A tag in the title opens the history of the title, below the title.
 *
 * The text is rendered without the act, so the page lists what it knows of each amending act in
 * `.tags`: a `span` with `data-act` and `data-applies`. `<provision-links>` has the address of
 * the histories (`data-href`), and lists the provisions that have a history (`data-provision`). A
 * listed provision that has no tag of its own gets a hollow sign, ▽, in the place of the tag. It
 * opens the history as a tag does.
 *
 * The words are those of the reader's language (js/words.js).
 */

import { say } from "./words.js";

/**
 * Returns the message key of a tag's hover text for {@code modification}.
 *
 * @param {string} modification
 * @returns {ScriptKey}
 */
const tagKey = (modification) => {
  switch (modification) {
    case "replaced":
      return "tag.replaced";
    case "inserted":
      return "tag.inserted";
    case "deleted":
      return "tag.deleted";
    case "renumbered":
      return "tag.renumbered";
    default:
      return "tag.amended";
  }
};

/**
 * Returns the number of an act from its CELEX number. For example, 32017R0815 gives "2017/815",
 * and 32019R0103R(01) gives "Corrigendum 1 to 2019/103". A value that is not a CELEX number of an
 * act is returned as it is.
 *
 * @param {string | undefined} celex
 * @returns {string}
 */
export const number = (celex) => {
  const act = /^\d(\d{4})[A-Z](\d+)(?:R\((\d+)\))?$/.exec(celex ?? "");
  if (!act) {
    return celex ?? "";
  }
  const name = `${act[1]}/${Number(act[2])}`;
  return act[3] ? say("act.corrigendum", { number: `${Number(act[3])}`, act: name }) : name;
};

/**
 * Returns what the page lists of the act of a tag, or null if it lists nothing.
 *
 * @param {HTMLElement} tag
 * @returns {HTMLElement | null}
 */
const listed = (tag) => {
  const act = tag.dataset.act;
  if (!act) {
    return null;
  }
  for (const each of document.querySelectorAll(".tags [data-act]")) {
    if (each instanceof HTMLElement && each.dataset.act === act) {
      return each;
    }
  }
  return null;
};

/**
 * Returns the hover text of a tag. For example, "Replaced by 2026/449 · applies from 1 October
 * 2026 · Article 2 of 2026/449". A tag with no `data-modification`, or with one that has no
 * message, says "Amended". Without the date, it says only what happened and which act did it.
 *
 * @param {HTMLElement} tag
 * @returns {string}
 */
export const said = (tag) => {
  const modification = tag.dataset.modification ?? "";
  const applies = listed(tag)?.dataset.applies;
  const change = say(tagKey(modification), {
    act: number(tag.dataset.act),
  });
  return applies ? `${change} · ${applies}` : change;
};

/**
 * Returns the occurrence of the text that `tag` is on: the nearest element with an id that holds it.
 *
 * @param {Element} tag
 * @returns {HTMLElement | null}
 */
export const occurrenceOf = (tag) => {
  const occurrence = tag.parentElement?.closest("[id]");
  return occurrence instanceof HTMLElement ? occurrence : null;
};

/**
 * A provision that has a history on the page: the element that its history goes after, and the
 * path of the provision in the address of the history. The path is the eId of an occurrence,
 * `deleted/` and the eId of a deleted provision that the text keeps, or `title`.
 *
 * @typedef {{ at: HTMLElement, path: string }} Provision
 */

/**
 * Returns the provision that is `occurrence`.
 *
 * @param {HTMLElement} occurrence
 * @returns {Provision}
 */
export const ofOccurrence = (occurrence) => ({ at: occurrence, path: occurrence.id });

/**
 * Returns the title of the act in `content`, or null if the text has no title.
 *
 * @param {ParentNode} content
 * @returns {HTMLElement | null}
 */
const titleIn = (content) => {
  const title = content.querySelector(".preface .long-title");
  return title instanceof HTMLElement ? title : null;
};

/**
 * Returns the provisions whose history `tag` opens:
 *
 * - The tag of a kept deletion that holds occurrences: each deleted provision in it (`data-deleted`).
 *   Its history goes below the block of the kept deletion.
 * - A tag in the title of the act: the title.
 * - Any other tag: the occurrence that it is on.
 *
 * @param {Element} tag
 * @returns {Provision[]}
 */
export const provisionsOf = (tag) => {
  const deletion = tag.closest(".deleted[data-deleted]");
  if (deletion instanceof HTMLElement && deletion.dataset.deleted) {
    const block = deletion;
    return deletion.dataset.deleted
      .split(" ")
      .filter(Boolean)
      .map((eId) => ({ at: block, path: `deleted/${eId}` }));
  }
  const preface = tag.closest(".preface");
  if (preface) {
    const title = titleIn(preface);
    return title ? [{ at: title, path: "title" }] : [];
  }
  const occurrence = occurrenceOf(tag);
  return occurrence ? [ofOccurrence(occurrence)] : [];
};

/**
 * Returns the address of the history of `provision`, or null if the page does not give the address
 * of the histories.
 *
 * @param {Provision} provision
 * @returns {string | null}
 */
export const history = (provision) => {
  const links = provision.at.ownerDocument.querySelector("provision-links");
  if (!(links instanceof HTMLElement) || !links.dataset.href) {
    return null;
  }
  return `${links.dataset.href}/${provision.path.split("/").map(encodeURIComponent).join("/")}`;
};

/**
 * Returns the element that the histories of `provision` follow: the heading of an occurrence with
 * a heading, or else the element of the provision.
 *
 * @param {Provision} provision
 * @returns {Element}
 */
const anchor = (provision) => provision.at.querySelector(":scope > .title") ?? provision.at;

/**
 * Returns the histories that follow `after`, one after the other.
 *
 * @param {Element} after
 * @returns {HTMLElement[]}
 */
const following = (after) => {
  const found = [];
  for (let next = after.nextElementSibling; next instanceof HTMLElement; next = next.nextElementSibling) {
    if (!next.classList.contains("provision-history")) {
      break;
    }
    found.push(next);
  }
  return found;
};

/**
 * Returns the history of `provision`, if it is open. The history of an occurrence with a heading
 * is after the heading. The history of any other provision is after its element, below its words.
 * Each history has the path of its provision in `data-provision`, because the histories of the
 * deleted provisions of one kept deletion follow one another.
 *
 * @param {Provision} provision
 * @returns {HTMLElement | null}
 */
const opened = (provision) =>
  following(anchor(provision)).find((each) => each.dataset.provision === provision.path) ?? null;

/**
 * Puts `box`, the history of `provision`, on the page: after the heading of an occurrence, or after
 * the element of any other provision, and after the histories that are there. Then the words of
 * the provision stay together, and the history is below them.
 *
 * @param {Provision} provision
 * @param {Element} box
 */
const place = (provision, box) => {
  const after = anchor(provision);
  const run = following(after);
  (run[run.length - 1] ?? after).after(box);
};

/**
 * Opens the history of `provision` below it.
 *
 * @param {Provision} provision
 * @returns {Promise<void>}
 */
const load = async (provision) => {
  const href = history(provision);
  if (!href) {
    return;
  }
  const box = provision.at.ownerDocument.createElement("div");
  box.className = "provision-history";
  box.dataset.provision = provision.path;
  box.setAttribute("role", "status");
  box.textContent = say("history.loading");
  place(provision, box);
  try {
    const response = await fetch(href, { headers: { Accept: "text/html" } });
    if (!response.ok) {
      throw new Error(`${response.status}`);
    }
    const made = new DOMParser().parseFromString(await response.text(), "text/html");
    const loaded = made.querySelector(".provision-history");
    if (!(loaded instanceof HTMLElement)) {
      throw new Error("no history");
    }
    loaded.dataset.provision = provision.path;
    box.replaceWith(loaded);
    loaded.scrollIntoView?.({ block: "nearest", behavior: "smooth" });
  } catch {
    box.textContent = say("history.failed");
  }
};

/**
 * Opens the histories of `provisions` below them, or closes them if one is open. A history that is
 * below the window comes into view. `from` is the tag or the link that the reader used. It says if
 * the histories are open (`aria-expanded`).
 *
 * @param {Provision[]} provisions
 * @param {HTMLElement} from
 * @returns {Promise<void>}
 */
export const toggle = async (provisions, from) => {
  const open = provisions.map(opened).filter((each) => each !== null);
  if (open.length > 0) {
    for (const each of open) {
      each.remove();
    }
    from.setAttribute("aria-expanded", "false");
    return;
  }
  const first = provisions[0];
  if (!first || !history(first)) {
    return;
  }
  from.setAttribute("aria-expanded", "true");
  await Promise.all(provisions.map(load));
};

/**
 * Custom element for a tag in the margin of a legal text.
 *
 * When connected, it sets its hover text if it has an amending act: the stored text has no words. Clicking the tag or pressing
 * Enter opens the history of its provision.
 */
export class TextTag extends HTMLElement {
  connectedCallback() {
    if (this.dataset.act) {
      this.title = said(this);
    }
    this.addEventListener("click", this.#handleClick);
    this.addEventListener("keydown", this.#handleKeyDown);
  }

  disconnectedCallback() {
    this.removeEventListener("click", this.#handleClick);
    this.removeEventListener("keydown", this.#handleKeyDown);
  }

  #handleClick = () => {
    this.open();
  };

  /**
   * @param {KeyboardEvent} event
   */
  #handleKeyDown = (event) => {
    if (event.key === "Enter" || event.key === " ") {
      event.preventDefault();
      this.open();
    }
  };

  /**
   * Opens the history of the provision of this tag, or closes it.
   */
  open() {
    const provisions = provisionsOf(this);
    if (provisions.length > 0) {
      void toggle(provisions, this);
    }
  }
}

/**
 * Gives each provision that `links` lists the sign ▽, if it is in `content` and has no tag of
 * its own. The sign is a button that opens the history of the provision. It does nothing if the
 * text is not there yet, or has these links already. A text that has the links of a different day
 * loses them first, with each history that is open: the text can stay when the day of the page
 * changes.
 *
 * Each listed provision has its path in `data-provision`: the eId of an occurrence, or `title` for
 * the title of the act. The sign of the title is at the start of the head of the text, and the
 * title has no tag of its own if no tag is in that head.
 *
 * @param {HTMLElement} links
 * @param {HTMLElement} content
 */
export const link = (links, content) => {
  if (!content.querySelector("[id]")) {
    return;
  }
  const wanted = `${links.dataset.href ?? ""} ${links.innerHTML}`;
  if (content.dataset.provisionLinks === wanted) {
    return;
  }
  for (const old of content.querySelectorAll(".provision-link, .provision-history")) {
    old.remove();
  }
  for (const tag of content.querySelectorAll("text-tag[aria-expanded]")) {
    tag.removeAttribute("aria-expanded");
  }
  content.dataset.provisionLinks = wanted;
  for (const each of links.querySelectorAll("[data-provision]")) {
    if (!(each instanceof HTMLElement) || !each.dataset.provision) {
      continue;
    }
    const sign = each.dataset.provision === "title" ? titleSign(content) : occurrenceSign(content, each.dataset.provision);
    if (!sign) {
      continue;
    }
    const { provision, host, label } = sign;
    const made = content.ownerDocument.createElement("button");
    made.type = "button";
    made.className = "provision-link";
    made.textContent = "▽";
    made.title = label;
    made.setAttribute("aria-label", label);
    made.setAttribute("aria-expanded", "false");
    made.addEventListener("click", () => {
      void toggle([provision], made);
    });
    host.prepend(made);
  }
};

/**
 * Where the sign ▽ of a provision goes: the provision, the element that holds the sign, and the
 * words of the sign.
 *
 * @typedef {{ provision: Provision, host: HTMLElement, label: string }} Sign
 */

/**
 * Returns the sign of the occurrence `eId` of `content`, or null if it is not there or has a tag of
 * its own.
 *
 * @param {HTMLElement} content
 * @param {string} eId
 * @returns {Sign | null}
 */
const occurrenceSign = (content, eId) => {
  const occurrence = content.ownerDocument.getElementById(eId);
  if (!occurrence || !content.contains(occurrence)) {
    return null;
  }
  const tagged = [...occurrence.querySelectorAll("text-tag")].some((tag) =>
    provisionsOf(tag).some((each) => each.path === eId),
  );
  return tagged ? null : { provision: ofOccurrence(occurrence), host: occurrence, label: say("history.provision") };
};

/**
 * Returns the sign of the title of the act in `content`, or null if the text has no title or a tag
 * is in the head of the text.
 *
 * @param {HTMLElement} content
 * @returns {Sign | null}
 */
const titleSign = (content) => {
  const title = titleIn(content);
  const head = title?.closest(".preface");
  if (!title || !(head instanceof HTMLElement) || head.querySelector("text-tag")) {
    return null;
  }
  return { provision: { at: title, path: "title" }, host: head, label: say("history.title") };
};

/**
 * Custom element that has the address of the histories of the provisions, and lists the
 * provisions that have a history. It puts the links on the text in the `.text-column` beside it after
 * each htmx swap, or at once if the text is there.
 */
export class ProvisionLinks extends HTMLElement {
  connectedCallback() {
    document.addEventListener("htmx:after:swap", this.#handleSwap);
    this.apply();
  }

  disconnectedCallback() {
    document.removeEventListener("htmx:after:swap", this.#handleSwap);
  }

  #handleSwap = () => {
    this.apply();
  };

  /**
   * Puts the links on the text, if it is there, and gives each tag the hover text of the day of
   * the page.
   */
  apply() {
    const content = this.parentElement?.querySelector(":scope > .text-column");
    if (content instanceof HTMLElement) {
      link(this, content);
      for (const tag of content.querySelectorAll("text-tag[data-act]")) {
        if (tag instanceof HTMLElement) {
          tag.title = said(tag);
        }
      }
    }
  }
}

if (!customElements.get("text-tag")) {
  customElements.define("text-tag", TextTag);
}

if (!customElements.get("provision-links")) {
  customElements.define("provision-links", ProvisionLinks);
}
