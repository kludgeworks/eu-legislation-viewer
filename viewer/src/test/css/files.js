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

/**
 * Returns the classes that the legal text writes: those of its templates (`jte/legaltext`), and
 * those of its rows (`Rows.java`). A class with a part from the data, such as `occurrence-article`,
 * is not in the list.
 *
 * @returns {Set<string>}
 */
export const written = () => {
  /** @type {Set<string>} */
  const found = new Set();
  /** @param {string} names */
  const add = (names) => {
    for (const name of names.split(/\s+/)) {
      if (/^[a-z][\w-]*$/.test(name)) {
        found.add(name);
      }
    }
  };
  for (const template of files(join(MAIN, "jte/legaltext"), ".jte")) {
    for (const [, names] of template.text.matchAll(/class="([^"]*)"/g)) {
      add((names ?? "").replaceAll(/\S*\$\{[^}]*\}\S*/g, " "));
    }
  }
  const rows = readFileSync(
    join(
      MAIN,
      "java/dev/groknull/kludgeworks/eu/legislation/viewer/legaltext/Rows.java",
    ),
    "utf8",
  );
  // block("div", "conclusions final"), time("doc-date") and new Fixed("class", "preamble")
  for (const [, names] of rows.matchAll(
    /(?:block\(\s*"[a-z0-9]+",|time\(|Fixed\("class",)\s*"([^"]+)"/g,
  )) {
    add(names ?? "");
  }
  // for (var name : List.of("annexes", "body")) { rows.put(name, block("div", name)); }
  for (const [, list] of rows.matchAll(
    /for \(var name :\s*List\.of\(([^)]*)\)\)\s*\{\s*rows\.put\(name, block\("[a-z]+", name\)/g,
  )) {
    add((list ?? "").replaceAll(/[",]/g, " "));
  }
  return found;
};
