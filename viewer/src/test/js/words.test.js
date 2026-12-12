// SPDX-License-Identifier: MIT
// @ts-check
import { afterEach, describe, expect, test } from "vitest";

// The words that the head of a page lists for the scripts (site/SiteDocument.kt). They are there
// before the script loads, as on a page.
document.head.innerHTML = `
  <meta name="words:image" content="[image]">
  <meta name="words:image.techDesign" content="Technical diagram">
  <meta name="words:fold.rows" content="Rows that are the same in the two texts: {rows}">
  <meta name="words:fold.rows.show" content="show">`;

const { say, describe: describeImages } =
  await import("../../main/resources/static/js/words.js");

afterEach(() => {
  document.body.innerHTML = "";
});

describe("say", () => {
  test("says a message that the page lists", () => {
    expect(say("fold.rows.show")).toBe("show");
  });

  test("puts each value in its slot", () => {
    expect(say("fold.rows", { rows: "12" })).toBe(
      "Rows that are the same in the two texts: 12",
    );
  });

  test("leaves a slot without a value as it is", () => {
    expect(say("fold.rows")).toBe(
      "Rows that are the same in the two texts: {rows}",
    );
  });

  test("returns a key that the page does not list as it is", () => {
    // @ts-expect-error intentionally testing an unknown key at runtime
    expect(say("not.listed")).toBe("not.listed");
  });
});

describe("ViewerSays", () => {
  test("shows its message with its values when connected", () => {
    document.body.innerHTML = `<viewer-says data-key="fold.rows" data-rows="7"></viewer-says>`;

    expect(document.querySelector("viewer-says")?.textContent).toBe(
      "Rows that are the same in the two texts: 7",
    );
  });

  test("shows a value as text, not as markup", () => {
    document.body.innerHTML = `<viewer-says data-key="fold.rows" data-rows="&lt;b&gt;7&lt;/b&gt;"></viewer-says>`;

    expect(document.querySelector("viewer-says b")).toBeNull();
  });
});

describe("the alternative text of an image", () => {
  test("is the message of the kind of the image", () => {
    document.body.innerHTML = `<img alt="" data-says-alt="image.techDesign">`;

    describeImages(document);

    expect(document.querySelector("img")?.getAttribute("alt")).toBe(
      "Technical diagram",
    );
  });

  test("is set again after an htmx swap", () => {
    document.body.innerHTML = `<img alt="" data-says-alt="image.techDesign">`;

    document.dispatchEvent(new Event("htmx:after:swap"));

    expect(document.querySelector("img")?.getAttribute("alt")).toBe(
      "Technical diagram",
    );
  });
});

describe("the word for an image", () => {
  test("is given to the stylesheet as a CSS string", () => {
    expect(
      document.documentElement.style.getPropertyValue("--word-image"),
    ).toBe('"[image]"');
  });
});
