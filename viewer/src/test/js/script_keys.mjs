// SPDX-License-Identifier: MIT
// @ts-check
/**
 * @file Generates the `ScriptKey` type (checked in as `script-keys.d.ts`) from `scripts.properties`
 * and extracts string literals from the page scripts using Vite's ESTree parser (`parseAst`),
 * avoiding regex scraping in Java tests.
 */
import { readFileSync, writeFileSync } from "node:fs";
import { resolve } from "node:path";
import { parseAst } from "vite";

const execroot = process.env.JS_BINARY__EXECROOT ?? process.cwd();

/**
 * Parses CLI flags `--bundle`, `--dts`, `--strings`, and `--js ...` into structured paths.
 *
 * @param {string[]} argv
 */
const parseArgs = (argv) => {
  /** @type {{ bundle: string, dts: string, strings: string, js: string[] }} */
  const parsed = { bundle: "", dts: "", strings: "", js: [] };
  let mode = "";
  for (const arg of argv) {
    if (arg === "--bundle" || arg === "--dts" || arg === "--strings" || arg === "--js") {
      mode = arg;
    } else if (mode === "--bundle") {
      parsed.bundle = arg;
    } else if (mode === "--dts") {
      parsed.dts = arg;
    } else if (mode === "--strings") {
      parsed.strings = arg;
    } else if (mode === "--js") {
      parsed.js.push(arg);
    }
  }
  return parsed;
};

/**
 * Reads keys from a `.properties` bundle file in declaration order.
 *
 * @param {string} content
 * @returns {string[]}
 */
const readKeys = (content) => {
  /** @type {string[]} */
  const keys = [];
  for (const rawLine of content.split(/\r?\n/u)) {
    const line = rawLine.trim();
    if (!line || line.startsWith("#") || line.startsWith("!")) {
      continue;
    }
    const separator = line.indexOf("=");
    if (separator > 0) {
      keys.push(line.slice(0, separator).trim());
    }
  }
  return keys;
};

/**
 * Collects every string literal and cooked template chunk from an ESTree AST node.
 *
 * @param {unknown} node
 * @param {Set<string>} found
 */
const collectStrings = (node, found) => {
  if (!node || typeof node !== "object") {
    return;
  }
  if (Array.isArray(node)) {
    for (const item of node) {
      collectStrings(item, found);
    }
    return;
  }
  const record = /** @type {Record<string, unknown>} */ (node);
  if (record.type === "Literal" && typeof record.value === "string") {
    found.add(record.value);
  } else if (
    record.type === "TemplateElement" &&
    record.value &&
    typeof record.value === "object"
  ) {
    const cooked = /** @type {{ cooked?: unknown }} */ (record.value).cooked;
    if (typeof cooked === "string") {
      found.add(cooked);
    }
  }
  for (const [key, value] of Object.entries(record)) {
    if (key !== "loc" && key !== "start" && key !== "end") {
      collectStrings(value, found);
    }
  }
};

const options = parseArgs(process.argv.slice(2));
const keys = readKeys(readFileSync(resolve(execroot, options.bundle), "utf8"));
const union = keys.map((key) => `  | ${JSON.stringify(key)}`).join("\n");
writeFileSync(
  resolve(execroot, options.dts),
  `// Generated from scripts.properties by //viewer/src/test/js:script_keys; do not edit.\n// Update it with: bazel run //viewer/src/test/js:write_script_keys\ndeclare type ScriptKey =\n${union};\n`,
  "utf8",
);

/** @type {Set<string>} */
const strings = new Set();
for (const file of options.js) {
  const ast = parseAst(readFileSync(resolve(execroot, file), "utf8"));
  collectStrings(ast, strings);
}
writeFileSync(
  resolve(execroot, options.strings),
  `${JSON.stringify([...strings].toSorted(), null, 2)}\n`,
  "utf8",
);
