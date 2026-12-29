// SPDX-License-Identifier: MIT
// @ts-check
import { parse } from "postcss";
import selectors from "postcss-selector-parser";
import { describe, expect, test } from "vitest";
import { stylesheets, users, written } from "./files.js";

/** The stylesheets, each with its parsed rules. */
const SHEETS = stylesheets().map((sheet) => ({
  path: sheet.path,
  root: parse(sheet.text),
}));

/** The stylesheets of the components: one for each component, in the folder `components`. */
const COMPONENTS = SHEETS.filter((sheet) =>
  sheet.path.startsWith("components/"),
);

/**
 * Returns the rules at the top of a stylesheet or of a block, without the comments.
 *
 * @param {import("postcss").Container} block
 * @returns {import("postcss").ChildNode[]}
 */
const rules = (block) =>
  (block.nodes ?? []).filter((node) => node.type !== "comment");

/**
 * Returns the layers that `site.css` declares, the weakest one first.
 *
 * @returns {string[]}
 */
const declared = () => {
  const site = SHEETS.find((sheet) => sheet.path === "site.css");
  const order = site ? rules(site.root)[0] : undefined;
  return order?.type === "atrule" && order.name === "layer" && !order.nodes
    ? order.params.split(",").map((name) => name.trim())
    : [];
};

/**
 * Returns the classes in the selectors of a stylesheet.
 *
 * @param {import("postcss").Root} root
 * @returns {Set<string>}
 */
const classes = (root) => {
  /** @type {Set<string>} */
  const found = new Set();
  const collect = selectors((selector) => {
    selector.walkClasses((each) => {
      found.add(each.value);
    });
  });
  root.walkRules((rule) => {
    collect.processSync(rule.selector);
  });
  root.walkAtRules("scope", (scope) => {
    collect.processSync(
      scope.params
        .replaceAll(/[()]|\bto\b/g, " ")
        .trim()
        .replaceAll(/\s+/g, ", "),
    );
  });
  return found;
};

describe("the layers", () => {
  test("the first rule of site.css declares the order of the layers", () => {
    expect(declared()).toEqual([
      "tokens",
      "base",
      "legaltext",
      "layout",
      "components",
    ]);
  });

  test.each(SHEETS)(
    "each rule of $path is in a layer that site.css declares",
    ({ root }) => {
      const outside = rules(root).filter(
        (rule) => !(rule.type === "atrule" && rule.name === "layer"),
      );
      /** @type {string[]} */
      const named = [];
      root.walkAtRules("layer", (layer) => {
        if (layer.nodes) {
          named.push(layer.params);
        }
      });

      expect(outside.map((rule) => rule.toString().slice(0, 60))).toEqual([]);
      expect(named.filter((name) => !declared().includes(name))).toEqual([]);
    },
  );
});

describe("the stylesheet of a component", () => {
  test("is found by these tests, if there is one", () => {
    expect(COMPONENTS.every((sheet) => sheet.path.endsWith(".css"))).toBe(true);
  });

  test.each(COMPONENTS)(
    "$path is one @scope block in the layer components",
    ({ root }) => {
      const top = rules(root);
      expect(top).toHaveLength(1);
      const layer = top[0];
      expect(
        layer?.type === "atrule" &&
          layer.name === "layer" &&
          layer.params === "components",
      ).toBe(true);
      const inside = layer?.type === "atrule" ? rules(layer) : [];
      expect(inside).toHaveLength(1);
      expect(inside[0]?.type === "atrule" && inside[0].name === "scope").toBe(
        true,
      );
    },
  );

  test("the tests read Kotlin views and page scripts", () => {
    const paths = users().map((user) => user.path);
    expect(paths).toEqual(
      expect.arrayContaining([
        expect.stringMatching(/\.kt$/),
        expect.stringMatching(/\.js$/),
      ]),
    );
  });

  test.each(COMPONENTS)(
    "each class of $path is in a Kotlin view or page script",
    ({ root }) => {
      const text = users()
        .map((user) => user.text)
        .join("\n");
      const unused = [...classes(root)].filter(
        (name) =>
          !new RegExp(
            `(?<![\\w-])${name.replaceAll(/[^\w-]/g, "\\$&")}(?![\\w-])`,
          ).test(text),
      );
      expect(unused).toEqual([]);
    },
  );
});

/**
 * The stylesheets whose scope has legal text in it, each with the classes that it shares with the
 * legal text: the classes that the stylesheet of the legal text names, and the classes that the
 * legal text writes. A rule with such a class also applies in the legal text, and it wins over the
 * rule of the legal text. Thus each shared class is here on purpose:
 * - `tag` and `deleted`: the view hides or colours the tags and the kept deletions.
 * - `occurrence`: the Whole text puts each difference in its occurrence.
 * - `table-frame`: Read lays out only the tables near the screen.
 * - `ledger`, `from`, `to`, `difference` and `differences` are classes of the comparison that the
 *   stylesheet of the legal text names: it shows the edits of each column of the ledger.
 * - `change`: a class of the old pages in `change-sequence.css`. The legal text of the page of an
 *   act also writes it. The old pages do not show that legal text.
 *
 * A stylesheet that has legal text below it and stops at it (`@scope (…) to (.legal-text)`) is not
 * here: its rules do not apply in the legal text.
 *
 * @type {Record<string, string[]>}
 */
const WITH_LEGAL_TEXT = {
  "components/annex-fold.css": [],
  "components/change-sequence.css": ["change", "deleted", "tag"],
  "components/differences.css": [
    "deleted",
    "difference",
    "differences",
    "ledger",
    "occurrence",
    "tag",
  ],
  "components/ledger.css": ["deleted", "from", "ledger", "tag", "to"],
  "components/read-text.css": ["table-frame", "tag"],
  "components/sidenote.css": [],
  "pages/act-page.css": [],
  "pages/outlined.css": [],
};

describe("a stylesheet with legal text in its scope", () => {
  const legal = SHEETS.find((sheet) => sheet.path === "legaltext.css");
  const law = new Set([...(legal ? classes(legal.root) : []), ...written()]);

  test("the stylesheet of the legal text is one @scope block of .legal-text", () => {
    const layer = legal ? rules(legal.root)[0] : undefined;
    const inside = layer?.type === "atrule" ? rules(layer) : [];
    expect(inside).toHaveLength(1);
    const scope = inside[0];
    expect(
      scope?.type === "atrule" &&
        scope.name === "scope" &&
        scope.params === "(.legal-text)",
    ).toBe(true);
  });

  // A selector in a scope starts below the root of the scope. Thus `.legal-text p` finds nothing:
  // the root of a legal text is `:scope`.
  test("the stylesheet of the legal text names its root :scope, not .legal-text", () => {
    /** @type {string[]} */
    const named = [];
    legal?.root.walkRules((rule) => {
      if (/\.legal-text(?![\w-])/.test(rule.selector)) {
        named.push(rule.selector);
      }
    });
    expect(named).toEqual([]);
  });

  // If these fail, the rows or the Kotlin views of the legal text changed their form, and written()
  // in files.js does not find their classes.
  test("the classes that the legal text writes are found", () => {
    expect([...written()]).toEqual(
      expect.arrayContaining(["content", "norm", "diff", "figure", "tag"]),
    );
  });

  test.each(Object.entries(WITH_LEGAL_TEXT))(
    "%s shares only these classes with the legal text: %j",
    (path, shared) => {
      const sheet = SHEETS.find((each) => each.path === path);
      expect(sheet).toBeDefined();
      const found = sheet
        ? [...classes(sheet.root)].filter((name) => law.has(name)).toSorted()
        : [];
      expect(found).toEqual(shared);
    },
  );
});
