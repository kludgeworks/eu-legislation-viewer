// SPDX-License-Identifier: MIT
// @ts-check
import { afterEach, describe, expect, test } from "vitest";

// The words that the head of a page lists for the scripts (site/SiteDocument.kt). They are there
// before the script loads, as on a page.
document.head.innerHTML = `
  <meta name="words:image" content="[image]">
  <meta name="words:image.techDesign" content="Technical diagram">
  <meta name="words:image.form" content="Form {number}">`;

const { say, describe: describeImages } =
  await import("../../main/resources/static/js/words.js");

afterEach(() => {
  document.body.innerHTML = "";
});

describe("say", () => {
  test("says a message that the page lists", () => {
    expect(say("image.techDesign")).toBe("Technical diagram");
  });

  test("puts each value in its slot", () => {
    expect(say("image.form", { number: "12" })).toBe("Form 12");
  });

  test("leaves a slot without a value as it is", () => {
    expect(say("image.form")).toBe("Form {number}");
  });

  test("returns a key that the page does not list as it is", () => {
    // @ts-expect-error intentionally testing an unknown key at runtime
    expect(say("not.listed")).toBe("not.listed");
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
