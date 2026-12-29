// SPDX-License-Identifier: MIT
// @ts-check
import { afterEach, describe, expect, test } from "vitest";
import {
  AT,
  locate,
  passed,
} from "../../main/resources/static/js/outline.js";

afterEach(() => {
  document.body.innerHTML = "";
});

/**
 * Returns the one element of the page that matches a selector.
 *
 * @param {string} selector
 * @returns {HTMLElement}
 */
const one = (selector) =>
  /** @type {HTMLElement} */ (document.querySelector(selector));

/**
 * Adds sections 1 to 4 to the page, the first `above` of them above the line the reader is at.
 *
 * @param {number} above
 */
const sections = (above) => {
  for (let n = 1; n <= 4; n++) {
    const section = document.createElement("section");
    section.id = `section-${n}`;
    const top = n <= above ? AT - 10 : AT + 100 * n;
    section.getBoundingClientRect = () => DOMRect.fromRect({ y: top });
    document.body.append(section);
  }
};

describe("passed", () => {
  test("finds the last place above the line the reader is at", () => {
    sections(2);
    const all = [...document.querySelectorAll("[id^='section-']")];
    expect(passed(all, false)).toBe(1);
    expect(passed([], false)).toBe(-1);
  });

  test("counts every place in the window as passed at the end of the page", () => {
    sections(2);
    const all = [...document.querySelectorAll("[id^='section-']")];
    // Sections 3 and 4 are at 440 and 540, in a window 768 high.
    expect(passed(all, true)).toBe(3);
  });
});

/** The contents of a page: two of its sections, one nested, and a section of another page. */
const CONTENTS = `
  <nav>
    <ul>
      <li><a href="#resources">Resources</a>
        <ul><li><a href="#act">Act</a></li></ul>
      </li>
      <li><a href="/about#what">What this is</a></li>
    </ul>
  </nav>
  <section id="resources"><section id="act"></section></section>`;

/**
 * Puts the top of a section of the page above or below the line the reader is at.
 *
 * @param {string} id
 * @param {boolean} above
 */
const at = (id, above) => {
  one(`#${id}`).getBoundingClientRect = () =>
    DOMRect.fromRect({ y: above ? AT - 10 : AT + 100 });
};

describe("locate", () => {
  test("marks the deepest section of the page the reader is in", () => {
    document.body.innerHTML = CONTENTS;
    at("resources", true);
    at("act", true);

    locate(one("nav"), document);

    expect(one("a[aria-current]").getAttribute("href")).toBe("#act");
  });

  test("marks the first section before the reader reaches it", () => {
    document.body.innerHTML = CONTENTS;
    at("resources", false);
    at("act", false);

    locate(one("nav"), document);

    expect(one("a[aria-current]").getAttribute("href")).toBe("#resources");
  });

  /** Contents with folded branches: Resources with its Act, then Problems with its Failed. */
  const FOLDED = `
    <nav>
      <ul>
        <li><a href="#resources">Resources</a><details open><summary></summary>
          <ul><li><a href="#act">Act</a></li></ul></details></li>
        <li><a href="#problems">Problems</a><details><summary></summary>
          <ul><li><a href="#failed">Failed</a></li></ul></details></li>
      </ul>
    </nav>
    <section id="resources"><section id="act"></section></section>
    <section id="problems"><section id="failed"></section></section>`;

  test("opens the branch of the section the reader is in", () => {
    document.body.innerHTML = FOLDED;
    at("resources", true);
    at("act", true);
    at("problems", true);
    at("failed", false);

    locate(one("nav"), document);

    expect(one("a[aria-current='location']").getAttribute("href")).toBe(
      "#problems",
    );
    const branches = /** @type {NodeListOf<HTMLDetailsElement>} */ (
      document.querySelectorAll("details")
    );
    expect(branches[1]?.open).toBe(true);
  });

  test("marks none if no link goes to the page", () => {
    document.body.innerHTML = `<nav><ul><li><a href="/about#what">What this is</a></li></ul></nav>`;

    locate(one("nav"), document);

    expect(document.querySelector("a[aria-current]")).toBeNull();
  });
});
