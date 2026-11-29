// SPDX-License-Identifier: MIT
// @ts-check
import { parse } from "postcss";
import { describe, expect, test } from "vitest";
import { stylesheets } from "./files.js";

/**
 * The colour of text and the colour that it is on, as colour variables. The contrast of each pair
 * is 4.5 to 1 or more in the light theme and in the dark theme (WCAG 2.2, 1.4.3).
 *
 * @type {[string, string][]}
 */
const PAIRS = [
  ...[
    "--ink",
    "--ink2",
    "--ink3",
    "--muted",
    "--muted2",
    "--faint",
    "--accent",
    "--accent-hover",
  ].flatMap((text) =>
    ["--bg", "--surface", "--surface2"].map(
      (ground) => /** @type {[string, string]} */ ([text, ground]),
    ),
  ),
  ...["--hover", "--accent-tint", "--band", "--chg-tint", "--target"].map(
    (ground) => /** @type {[string, string]} */ (["--ink", ground]),
  ),
  ["--on-fill", "--accent-fill"],
  ["--warn-ink", "--warn-bg"],
  ["--ins-ink", "--ins-bg"],
  ["--del-ink", "--del-bg"],
  ["--corr-ink", "--corr-bg"],
  ["--code-name", "--surface"],
  ["--code-number", "--surface"],
  ["--code-keyword", "--surface"],
];

/**
 * Returns the light value and the dark value of each colour variable of `site.css` that is a hex
 * colour.
 *
 * @returns {Map<string, { light: string, dark: string }>}
 */
const colours = () => {
  const site = stylesheets().find((sheet) => sheet.path === "site.css");
  /** @type {Map<string, { light: string, dark: string }>} */
  const found = new Map();
  parse(site?.text ?? "").walkDecls(/^--/, (declaration) => {
    if (
      declaration.parent?.type !== "rule" ||
      declaration.parent.selector !== ":root"
    ) {
      return;
    }
    const both =
      /^light-dark\(\s*(#[0-9a-f]{3,6})\s*,\s*(#[0-9a-f]{3,6})\s*\)$/i.exec(
        declaration.value,
      );
    const one = /^#[0-9a-f]{3,6}$/i.exec(declaration.value);
    if (both?.[1] && both[2]) {
      found.set(declaration.prop, { light: both[1], dark: both[2] });
    } else if (one) {
      found.set(declaration.prop, { light: one[0], dark: one[0] });
    }
  });
  return found;
};

/**
 * Returns the relative luminance of a hex colour (WCAG 2.2).
 *
 * @param {string} hex
 * @returns {number}
 */
const luminance = (hex) => {
  const digits =
    hex.length === 4 ? hex.slice(1).replaceAll(/./g, "$&$&") : hex.slice(1);
  const [red = 0, green = 0, blue = 0] = [0, 2, 4].map((at) => {
    const part = Number.parseInt(digits.slice(at, at + 2), 16) / 255;
    return part <= 0.04045 ? part / 12.92 : ((part + 0.055) / 1.055) ** 2.4;
  });
  return 0.2126 * red + 0.7152 * green + 0.0722 * blue;
};

/**
 * Returns the contrast of two hex colours (WCAG 2.2): from 1 to 21.
 *
 * @param {string} one
 * @param {string} other
 * @returns {number}
 */
export const contrast = (one, other) => {
  const [dark = 0, light = 0] = [luminance(one), luminance(other)].toSorted(
    (a, b) => a - b,
  );
  return (light + 0.05) / (dark + 0.05);
};

describe("contrast", () => {
  test("is 21 for black on white and 1 for a colour on the same colour", () => {
    expect(contrast("#000", "#ffffff")).toBeCloseTo(21, 5);
    expect(contrast("#1f4d3f", "#1f4d3f")).toBe(1);
  });

  describe.each(/** @type {const} */ (["light", "dark"]))(
    "in the %s theme",
    (theme) => {
      const all = colours();

      test.each(PAIRS)("%s on %s is 4.5 to 1 or more", (text, ground) => {
        const ink = all.get(text);
        const paper = all.get(ground);
        expect(ink, `${text} is a hex colour in site.css`).toBeDefined();
        expect(paper, `${ground} is a hex colour in site.css`).toBeDefined();
        expect(
          contrast(ink?.[theme] ?? "#000", paper?.[theme] ?? "#000"),
        ).toBeGreaterThanOrEqual(4.5);
      });
    },
  );
});
