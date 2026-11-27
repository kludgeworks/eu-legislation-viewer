// SPDX-License-Identifier: MIT
// @ts-check
import { parse } from "postcss";
import selectors from "postcss-selector-parser";
import { describe, expect, test } from "vitest";
import { OLD, stylesheets, users } from "./files.js";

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
      "legacy",
      "layout",
      "components",
      "legaltext",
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

  test.each(SHEETS.filter((sheet) => !OLD.has(sheet.path)))(
    "$path, a new stylesheet, is not in the layer of the old pages",
    ({ root }) => {
      root.walkAtRules("layer", (layer) => {
        expect(layer.params).not.toBe("legacy");
      });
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

  test.each(COMPONENTS)(
    "each class of $path is in a template or a page script",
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
