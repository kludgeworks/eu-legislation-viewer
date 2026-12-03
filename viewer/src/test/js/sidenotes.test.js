// SPDX-License-Identifier: MIT
// @ts-check
import { afterEach, describe, expect, test } from "vitest";
import {
  piece,
  wireCellHighlights,
} from "../../main/resources/static/js/sidenotes.js";

afterEach(() => {
  document.body.innerHTML = "";
});

const PARTS = `
  <template id="sidenote-pieces"><span id="published-1">2024/2609: Commission Regulation (EU) 2024/2609
2024/2619: Commission Regulation (EU) 2024/2619</span><div id="dates-1"><span class="applies">2024/2609 applies from 28 April 2025</span><span class="applies">2024/2619 applies from 29 April 2025</span></div></template>`;

describe("piece", () => {
  test("finds a piece in the template, and none without one", () => {
    document.body.innerHTML = PARTS;

    expect(piece("dates-1")?.children).toHaveLength(2);
    expect(piece("dates-2")).toBeNull();
    expect(piece(undefined)).toBeNull();
  });
});

describe("MadeBy", () => {
  test("takes its hover text from its piece", () => {
    document.body.innerHTML = `${PARTS}<made-by class="made" data-published="published-1">Replaced by 2024/2609 and 2024/2619 together</made-by>`;

    const made = /** @type {HTMLElement} */ (document.querySelector("made-by"));

    expect(made.title).toBe(
      "2024/2609: Commission Regulation (EU) 2024/2609\n2024/2619: Commission Regulation (EU) 2024/2619",
    );
  });

  test("has no hover text when its piece is not sent", () => {
    document.body.innerHTML = `<made-by class="made" data-published="published-1">Replaced by 2024/2609</made-by>`;

    expect(
      /** @type {HTMLElement} */ (document.querySelector("made-by")).title,
    ).toBe("");
  });
});

describe("SharedDates", () => {
  test("copies its date lines into the fold when it opens, once", () => {
    document.body.innerHTML = `${PARTS}<shared-dates data-dates="dates-1"><details class="dates"><summary>2 dates · <span class="show">show</span></summary></details></shared-dates>`;
    const shared =
      /** @type {import("../../main/resources/static/js/sidenotes.js").SharedDates} */ (
        document.querySelector("shared-dates")
      );
    const details = /** @type {HTMLDetailsElement} */ (
      shared.querySelector("details")
    );

    shared.fill();
    expect(details.querySelectorAll(".applies")).toHaveLength(0);

    details.open = true;
    shared.fill();
    shared.fill();

    expect(
      Array.from(
        details.querySelectorAll(".applies"),
        (line) => line.textContent,
      ),
    ).toEqual([
      "2024/2609 applies from 28 April 2025",
      "2024/2619 applies from 29 April 2025",
    ]);
    // The piece stays in the template for the other sidenotes
    expect(piece("dates-1")?.children).toHaveLength(2);
  });
});

describe("wireCellHighlights", () => {
  test("pairs hover and focus on act links without adding tab stops to cells", () => {
    document.body.innerHTML = `
      <section class="difference" id="difference-1">
        <aside class="sidenote">
          <ul class="cell-notes">
            <li class="cell-note" data-cell="t0-r2-c1">
              <span class="made">Ethephon · <a href="https://example.test/1">2024/2609</a></span>
            </li>
            <li class="cell-note" data-cell="t0-r3">
              <span class="made"><a href="https://example.test/2">2026/742</a></span>
            </li>
          </ul>
        </aside>
        <table>
          <tr data-cell="t0-r2"><td data-cell="t0-r2-c1">0,5</td></tr>
          <tr data-cell="t0-r3"><td data-cell="t0-r3-c0">Apricots</td><td data-cell="t0-r3-c1">0,2</td></tr>
        </table>
      </section>
    `;
    const cleanup = wireCellHighlights(document);
    const noteCell = document.querySelector('.cell-note[data-cell="t0-r2-c1"]');
    const td = document.querySelector('td[data-cell="t0-r2-c1"]');
    const link = noteCell?.querySelector("a");
    const wholeRowNote = document.querySelector(
      '.cell-note[data-cell="t0-r3"]',
    );
    const wholeRowTr = document.querySelector('tr[data-cell="t0-r3"]');
    const wholeRowTd = document.querySelector('td[data-cell="t0-r3-c1"]');

    expect(td?.getAttribute("tabindex")).toBeNull();

    // Pointer hover on sidenote line highlights both note and paired cell.
    noteCell?.dispatchEvent(new MouseEvent("mouseover", { bubbles: true }));
    expect(noteCell?.classList.contains("is-pointed")).toBe(true);
    expect(td?.classList.contains("is-pointed")).toBe(true);
    noteCell?.dispatchEvent(new MouseEvent("mouseout", { bubbles: true }));
    expect(td?.classList.contains("is-pointed")).toBe(false);

    // Keyboard focus on the act link highlights the note and paired cell.
    link?.dispatchEvent(new FocusEvent("focusin", { bubbles: true }));
    expect(noteCell?.classList.contains("is-focused")).toBe(true);
    expect(td?.classList.contains("is-focused")).toBe(true);

    // The pointer that passes over the cell and leaves it keeps the highlight of the focus.
    td?.dispatchEvent(new MouseEvent("mouseover", { bubbles: true }));
    td?.dispatchEvent(new MouseEvent("mouseout", { bubbles: true }));
    expect(td?.classList.contains("is-focused")).toBe(true);
    expect(noteCell?.classList.contains("is-focused")).toBe(true);

    link?.dispatchEvent(new FocusEvent("focusout", { bubbles: true }));
    expect(noteCell?.classList.contains("is-focused")).toBe(false);
    expect(td?.classList.contains("is-focused")).toBe(false);

    // Hovering any td inside a whole-row change highlights the whole tr and row sidenote.
    wholeRowTd?.dispatchEvent(new MouseEvent("mouseover", { bubbles: true }));
    expect(wholeRowNote?.classList.contains("is-pointed")).toBe(true);
    expect(wholeRowTr?.classList.contains("is-pointed")).toBe(true);
    wholeRowTd?.dispatchEvent(new MouseEvent("mouseout", { bubbles: true }));
    expect(wholeRowTr?.classList.contains("is-pointed")).toBe(false);

    cleanup();
  });

  test("pairs a line that names many rows with each of its rows", () => {
    document.body.innerHTML = `
      <section class="difference" id="difference-1">
        <aside class="sidenote">
          <ul class="cell-notes">
            <li class="cell-note" data-cell="t0-r1 t0-r2">
              <span class="made">2 rows deleted · <a href="https://example.test/1">2017/815</a></span>
            </li>
          </ul>
        </aside>
        <table>
          <tr data-cell="t0-r1"><td data-cell="t0-r1-c0">A</td></tr>
          <tr data-cell="t0-r2"><td data-cell="t0-r2-c0">B</td></tr>
          <tr data-cell="t0-r3"><td data-cell="t0-r3-c0">C</td></tr>
        </table>
      </section>
    `;
    const cleanup = wireCellHighlights(document);
    const note = document.querySelector(".cell-note");
    const rows = Array.from(document.querySelectorAll("tr"));
    const pointed = () => rows.map((row) => row.classList.contains("is-pointed"));

    // The line outlines each row that it names, and no other row.
    note?.dispatchEvent(new MouseEvent("mouseover", { bubbles: true }));
    expect(pointed()).toEqual([true, true, false]);
    note?.dispatchEvent(new MouseEvent("mouseout", { bubbles: true }));
    expect(pointed()).toEqual([false, false, false]);

    // A row outlines itself and the line that names it.
    rows[1]
      ?.querySelector("td")
      ?.dispatchEvent(new MouseEvent("mouseover", { bubbles: true }));
    expect(pointed()).toEqual([false, true, false]);
    expect(note?.classList.contains("is-pointed")).toBe(true);

    // The focus on the act link outlines each row of the line.
    note
      ?.querySelector("a")
      ?.dispatchEvent(new FocusEvent("focusin", { bubbles: true }));
    expect(rows.map((row) => row.classList.contains("is-focused"))).toEqual([
      true,
      true,
      false,
    ]);

    cleanup();
  });
});
