// SPDX-License-Identifier: MIT
// @ts-check
/**
 * @file The files that the tests of the stylesheets read: the stylesheets, the templates and the
 * page scripts.
 */
import { readdirSync, readFileSync } from "node:fs";
import { join, relative } from "node:path";

const MAIN = join(import.meta.dirname, "../../main");

/** The folder of the stylesheets. */
export const CSS = join(MAIN, "resources/static/css");

/** The stylesheets of the old pages. They keep their old rules until their pages change. */
export const OLD = new Set([
  "site.css",
  "catalogue.css",
  "comparison.css",
  "legaltext.css",
]);

/**
 * Returns the files below `folder` that end with `ending`, each with its path from `folder` and
 * its text.
 *
 * @param {string} folder
 * @param {string} ending
 * @returns {{ path: string, text: string }[]}
 */
export const files = (folder, ending) =>
  readdirSync(folder, { recursive: true, encoding: "utf8" })
    .filter((name) => name.endsWith(ending))
    .toSorted()
    .map((name) => ({
      path: relative(folder, join(folder, name)),
      text: readFileSync(join(folder, name), "utf8"),
    }));

/** The stylesheets. */
export const stylesheets = () => files(CSS, ".css");

/** The text of each template and each page script: where a class is used. */
export const users = () => [
  ...files(join(MAIN, "jte"), ".jte"),
  ...files(join(MAIN, "resources/static/js"), ".js"),
];
