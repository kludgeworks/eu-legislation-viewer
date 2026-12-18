// SPDX-License-Identifier: MIT
// @ts-check
/**
 * @file The files that the tests of the stylesheets read.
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

/** The JTE templates, Kotlin views and page scripts that can use a class. */
export const users = () => [
  ...files(join(MAIN, "jte"), ".jte"),
  ...files(join(MAIN, "kotlin"), ".kt"),
  ...files(join(MAIN, "resources/static/js"), ".js"),
];

/**
 * Returns the classes that the legal text writes in its Kotlin views and rows (`Rows.java`).
 * A class with a part from the data, such as `occurrence-article`, is not in the list.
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
  const views = join(
    MAIN,
    "kotlin/dev/groknull/kludgeworks/eu/legislation/viewer/legaltext",
  );
  for (const view of files(views, ".kt")) {
    for (const [, args] of view.text.matchAll(/\bclasses\s*\(([^)]*)\)/g)) {
      for (const [, literal] of (args ?? "").matchAll(
        /(?:^|,)\s*"([^"\\$]*)"\s*(?=,|$)/g,
      )) {
        add(literal ?? "");
      }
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
