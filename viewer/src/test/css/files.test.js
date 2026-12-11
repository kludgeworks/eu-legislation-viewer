// SPDX-License-Identifier: MIT
// @ts-check
import { mkdtempSync, mkdirSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { afterAll, expect, test } from "vitest";
import { users, written } from "./files.js";

const main = mkdtempSync(join(tmpdir(), "css-files-"));
const rows = join(main, "java/dev/groknull/kludgeworks/eu/legislation/viewer/legaltext");
mkdirSync(rows, { recursive: true });
writeFileSync(join(rows, "Rows.java"), "");
const kotlin = join(main, "kotlin/dev/example/legaltext");
mkdirSync(kotlin, { recursive: true });
writeFileSync(
  join(kotlin, "View.kt"),
  'classes("kotlin-only", "another")\nclasses("occurrence-$kind")\nclasses("prefix-" + kind)\n',
);
afterAll(() => rmSync(main, { recursive: true, force: true }));

test("Kotlin sources are searched for class uses", () => {
  expect(users(main).some((file) => file.text.includes("kotlin-only"))).toBe(true);
});

test("Kotlin legal text classes are found without a JTE folder", () => {
  expect([...written(main)]).toEqual(expect.arrayContaining(["kotlin-only", "another"]));
  expect(written(main).has("occurrence-")).toBe(false);
  expect(written(main).has("prefix-")).toBe(false);
});
