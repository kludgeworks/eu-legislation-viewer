// SPDX-License-Identifier: MIT
// @ts-check
/**
 * @file The pieces that the sidenotes of a comparison repeat, comparison/sidenotepieces.jte.
 *
 * The view sends each piece once, in `<template id="sidenote-pieces">`, before the differences. A
 * sidenote names its pieces by id. `<made-by>` takes its hover text from its piece: how the acts
 * that made the difference were published. `<shared-dates>` fills its fold of dates from its piece
 * when the reader first opens it.
 */

/**
 * Returns the piece with the id `id`, or null if the page has no such piece.
 *
 * @param {string | undefined} id
 * @returns {Element | null}
 */
export const piece = (id) => {
  const pieces = document.getElementById("sidenote-pieces");
  if (!id || !(pieces instanceof HTMLTemplateElement)) {
    return null;
  }
  return pieces.content.getElementById(id);
};

/**
 * Custom element for who made a difference, for example "Replaced by 2024/2609 and 2025/115
 * together". Its hover text is its piece, named by `data-published`.
 */
export class MadeBy extends HTMLElement {
  connectedCallback() {
    const published = piece(this.dataset.published);
    if (published) {
      this.title = published.textContent ?? "";
    }
  }
}

/**
 * Custom element around a fold of dates, `<details class="dates">`. When the reader first opens
 * the fold, it copies the date lines of its piece, named by `data-dates`, after the summary.
 */
export class SharedDates extends HTMLElement {
  connectedCallback() {
    this.addEventListener("toggle", this.#handleToggle, true);
  }

  disconnectedCallback() {
    this.removeEventListener("toggle", this.#handleToggle, true);
  }

  #handleToggle = () => {
    this.fill();
  };

  /** Copies the date lines into the fold, once. */
  fill() {
    const details = this.querySelector("details");
    const dates = piece(this.dataset.dates);
    if (!details?.open || !dates || details.querySelector(".applies")) {
      return;
    }
    details.append(
      ...Array.from(dates.childNodes, (node) => node.cloneNode(true)),
    );
  }
}

if (!customElements.get("made-by")) {
  customElements.define("made-by", MadeBy);
}
if (!customElements.get("shared-dates")) {
  customElements.define("shared-dates", SharedDates);
}

/**
 * The classes of a pair of a cell and its sidenote line: one while the pointer is on the pair, and
 * one while the act link of the line has the focus. Each has its own class, so that the pointer
 * that leaves the pair does not remove the highlight that the focus gives, and the reverse.
 */
const POINTED = "is-pointed";
const FOCUSED = "is-focused";

/**
 * Resolves the active `data-cell` identifier within `scope` for a hovered or focused element.
 * When hovering a cell inside a whole-row change whose sidenote only names the row (`t0-r5`),
 * falls back to the enclosing `tr[data-cell]`.
 *
 * @param {Element} scope
 * @param {EventTarget | null} target
 * @returns {string | null}
 */
const activeCell = (scope, target) => {
  if (!(target instanceof Element)) {
    return null;
  }
  const holder = target.closest("[data-cell]");
  if (!holder || !(holder instanceof HTMLElement) || !scope.contains(holder)) {
    return null;
  }
  const id = holder.dataset.cell;
  if (!id) {
    return null;
  }
  if (holder.closest(".sidenote")) {
    return id;
  }
  if (scope.querySelector(`.sidenote [data-cell~="${CSS.escape(id)}"]`)) {
    return id;
  }
  const row = holder.parentElement?.closest("tr[data-cell]");
  if (row instanceof HTMLElement && row.dataset.cell) {
    return row.dataset.cell;
  }
  return null;
};

/**
 * Toggles `kind`, the class of a highlight, on each element within `scope` that has one of the ids
 * of `cellIds`. A sidenote line can name many cells and rows: its `data-cell` is a list of ids,
 * separated by spaces. A cell has one id, and the line that names it has the same highlight.
 *
 * @param {Element} scope
 * @param {string | null} cellIds
 * @param {string} kind
 * @param {boolean} on
 */
const setHighlight = (scope, cellIds, kind, on) => {
  if (!cellIds) {
    return;
  }
  for (const id of cellIds.split(" ").filter(Boolean)) {
    for (const el of scope.querySelectorAll(`[data-cell~="${CSS.escape(id)}"]`)) {
      el.classList.toggle(kind, on);
    }
  }
};

/** @param {Event} event */
const onOver = (event) => {
  const target = event.target;
  if (!(target instanceof Element)) {
    return;
  }
  const scope = target.closest(".difference, .ledger-row");
  if (!scope) {
    return;
  }
  setHighlight(scope, activeCell(scope, target), POINTED, true);
};

/** @param {Event} event */
const onOut = (event) => {
  if (!(event instanceof MouseEvent)) {
    return;
  }
  const target = event.target;
  if (!(target instanceof Element)) {
    return;
  }
  const scope = target.closest(".difference, .ledger-row");
  if (!scope) {
    return;
  }
  const cellId = activeCell(scope, target);
  const next = activeCell(scope, event.relatedTarget);
  if (cellId && cellId !== next) {
    setHighlight(scope, cellId, POINTED, false);
  }
};

/** @param {Event} event */
const onFocusIn = (event) => {
  const target = event.target;
  if (!(target instanceof Element)) {
    return;
  }
  const note = target.closest(".sidenote [data-cell]");
  const scope = note?.closest(".difference, .ledger-row");
  if (note instanceof HTMLElement && scope && note.dataset.cell) {
    setHighlight(scope, note.dataset.cell, FOCUSED, true);
  }
};

/** @param {Event} event */
const onFocusOut = (event) => {
  if (!(event instanceof FocusEvent)) {
    return;
  }
  const target = event.target;
  if (!(target instanceof Element)) {
    return;
  }
  const note = target.closest(".sidenote [data-cell]");
  const scope = note?.closest(".difference, .ledger-row");
  if (note instanceof HTMLElement && scope && note.dataset.cell) {
    const related = event.relatedTarget;
    if (related instanceof Element && note.contains(related)) {
      return;
    }
    setHighlight(scope, note.dataset.cell, FOCUSED, false);
  }
};

/**
 * Wires pointer hover and keyboard focus pairing on table sidenote lines and table cells inside
 * `root`. Focusing an act link inside `.cell-note[data-cell]` highlights both the sidenote line
 * and its paired cell or row without adding tab stops to table cells.
 *
 * @param {Document | Element} root
 * @returns {() => void} cleanup function
 */
export const wireCellHighlights = (root = document) => {
  root.addEventListener("mouseover", onOver);
  root.addEventListener("mouseout", onOut);
  root.addEventListener("focusin", onFocusIn);
  root.addEventListener("focusout", onFocusOut);

  return () => {
    root.removeEventListener("mouseover", onOver);
    root.removeEventListener("mouseout", onOut);
    root.removeEventListener("focusin", onFocusIn);
    root.removeEventListener("focusout", onFocusOut);
  };
};

if (typeof document !== "undefined") {
  wireCellHighlights(document);
}
