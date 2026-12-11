// SPDX-License-Identifier: MIT
// @ts-check
/**
 * @file The files that the tests of the stylesheets read: the stylesheets, the templates, the
 * Kotlin views and the page scripts.
 */
import { existsSync, readdirSync, readFileSync } from "node:fs";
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
  (existsSync(folder) ? readdirSync(folder, { recursive: true, encoding: "utf8" }) : [])
    .filter((name) => name.endsWith(ending))
    .toSorted()
    .map((name) => ({
      path: relative(folder, join(folder, name)),
      text: readFileSync(join(folder, name), "utf8"),
    }));

/** The stylesheets. */
export const stylesheets = () => files(CSS, ".css");

/**
 * The text of each template, each Kotlin view and each page script: where a class is used.
 *
 * @param {string} [main] the folder of the main sources
 */
export const users = (main = MAIN) => [
  ...files(join(main, "jte"), ".jte"),
  ...files(join(main, "resources/static/js"), ".js"),
  ...files(join(main, "kotlin"), ".kt"),
];

/**
 * Returns the classes that the legal text writes: those of its templates (`jte/legaltext`), and
 * those of its rows (`Rows.java`). A class with a part from the data, such as `occurrence-article`,
 * is not in the list.
 *
 * @param {string} [main]
 * @returns {Set<string>}
 */
export const written = (main = MAIN) => {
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
  for (const template of files(join(main, "jte/legaltext"), ".jte")) {
    for (const [, names] of template.text.matchAll(/class="([^"]*)"/g)) {
      add((names ?? "").replaceAll(/\S*\$\{[^}]*\}\S*/g, " "));
    }
  }
  const rows = readFileSync(
    join(
      main,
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
  for (const source of files(join(main, "kotlin"), ".kt")) {
    if (!source.path.split(/[\\/]/).includes("legaltext")) continue;
    for (const [, args] of source.text.matchAll(/\bclasses\s*\(([^)]*)\)/gs)) {
      for (const [, literal, rest] of (args ?? "").matchAll(/"([^"\\]*(?:\\.[^"\\]*)*)"\s*([^,]*)/g)) {
        // A data-dependent class is excluded, as with an Ending in Rows.java.
        if (!(literal ?? "").includes("$") && !(rest ?? "").includes("+")) {
          add(literal ?? "");
        }
      }
    }
  }
  return found;
};
