// SPDX-License-Identifier: MIT
// @ts-check
import { afterEach, describe, expect, test, vi } from "vitest";
import {
  history,
  link,
  number,
  ofOccurrence,
  occurrenceOf,
  provisionsOf,
  said,
  toggle,
} from "../../main/resources/static/js/tags.js";

// The words that the head of a page lists for the scripts (site/SiteDocument.kt)
document.head.innerHTML = `
  <meta name="words:tag.replaced" content="Replaced by {act}">
  <meta name="words:tag.inserted" content="Inserted by {act}">
  <meta name="words:tag.amended" content="Amended by {act}">
  <meta name="words:act.corrigendum" content="Corrigendum {number} to {act}">
  <meta name="words:history.provision" content="History of this provision">
  <meta name="words:history.title" content="History of the title">
  <meta name="words:history.loading" content="Loading the history…">
  <meta name="words:history.failed" content="The history of this provision did not load. Try again.">`;

afterEach(() => {
  document.body.innerHTML = "";
  vi.restoreAllMocks();
});

/**
 * Returns the tag of the page.
 *
 * @returns {HTMLElement}
 */
const tag = () => /** @type {HTMLElement} */ (document.querySelector(".tag"));

describe("number", () => {
  test("names an act by its year and number", () => {
    expect(number("32017R0815")).toBe("2017/815");
    expect(number("32015L0849")).toBe("2015/849");
  });

  test("names a corrigendum with the act it corrects", () => {
    expect(number("32019R0103R(01)")).toBe("Corrigendum 1 to 2019/103");
  });

  test("returns anything else as it is", () => {
    expect(number("not a CELEX number")).toBe("not a CELEX number");
    expect(number(undefined)).toBe("");
  });
});

describe("said", () => {
  test("says what happened and which act did it", () => {
    document.body.innerHTML = `<text-tag class="tag" data-act="32017R0815" data-modification="replaced">▼</text-tag>`;

    expect(said(tag())).toBe("Replaced by 2017/815");
  });

  test("says when the act applies, where the page lists it", () => {
    document.body.innerHTML = `<div class="tags" hidden><span data-act="32026R0449"
      data-applies="applies from 1 October 2026 · Article 2 of 2026/449"></span></div>
      <text-tag class="tag" data-act="32026R0449" data-modification="replaced">▼</text-tag>`;

    expect(said(tag())).toBe("Replaced by 2026/449 · applies from 1 October 2026 · Article 2 of 2026/449");
  });

  test("says amended if the tag does not say what happened", () => {
    document.body.innerHTML = `<text-tag class="tag" data-act="32017R0815">▼</text-tag>`;

    expect(said(tag())).toBe("Amended by 2017/815");
  });
});

/**
 * Puts a text with one tagged paragraph and one paragraph without a tag on the page, with the
 * address of the histories.
 *
 * @param {string} [listed] the eIds that the page lists as having a history
 */
const text = (listed = "") => {
  document.body.innerHTML = `
    <div id="text">
      <provision-links hidden data-href="/eli/reg/2008/767/2026-11-17/eng/provision">${listed
        .split(" ")
        .filter(Boolean)
        .map((provision) => `<span data-provision="${provision}"></span>`)
        .join("")}</provision-links>
      <div class="text-column">
        <div id="art_6"><h3 class="title">Article 6</h3>
          <div id="art_6/par_1"><span class="num">1.</span><p>One.</p></div>
          <div id="art_6/par_2"><text-tag class="tag" data-act="32024R1356" data-modification="replaced"></text-tag><span class="num">2.</span><p>Two.</p></div>
        </div>
      </div>
    </div>`;
};

/**
 * Makes `fetch` answer with `body`.
 *
 * @param {string} body
 * @param {boolean} [ok]
 * @returns {import("vitest").Mock}
 */
const answer = (body, ok = true) => {
  const fetched = vi.fn(async () => ({ ok, status: ok ? 200 : 404, text: async () => body }));
  vi.stubGlobal("fetch", fetched);
  return fetched;
};

const occurrence = (/** @type {string} */ id) => /** @type {HTMLElement} */ (document.getElementById(id));

/**
 * Returns the provision of the occurrence `id` of the page.
 *
 * @param {string} id
 */
const provision = (id) => [ofOccurrence(occurrence(id))];

describe("history", () => {
  test("is the address of the histories with the path of the provision", () => {
    text();

    expect(history(ofOccurrence(occurrence("art_6/par_2")))).toBe(
      "/eli/reg/2008/767/2026-11-17/eng/provision/art_6/par_2",
    );
  });

  test("is null on a page without the address of the histories", () => {
    document.body.innerHTML = `<div id="art_6"></div>`;

    expect(history(ofOccurrence(occurrence("art_6")))).toBeNull();
  });
});

describe("toggle", () => {
  test("loads the history under the provision, and closes it again", async () => {
    text();
    const fetched = answer(`<aside class="provision-history"><p>History of Article 6(2)</p></aside>`);
    const from = tag();

    await toggle(provision("art_6/par_2"), from);

    expect(fetched).toHaveBeenCalledWith("/eli/reg/2008/767/2026-11-17/eng/provision/art_6/par_2", expect.anything());
    expect(occurrence("art_6/par_2").nextElementSibling?.textContent).toBe("History of Article 6(2)");
    expect(from.getAttribute("aria-expanded")).toBe("true");

    await toggle(provision("art_6/par_2"), from);

    expect(document.querySelector(".provision-history")).toBeNull();
    expect(from.getAttribute("aria-expanded")).toBe("false");
  });

  test("puts the history of an article after its heading", async () => {
    text();
    answer(`<aside class="provision-history">History</aside>`);

    await toggle(provision("art_6"), tag());

    expect(occurrence("art_6").querySelector(".title")?.nextElementSibling?.className).toBe(
      "provision-history",
    );
  });

  test("keeps the history of a paragraph open when the history of its article opens", async () => {
    text();
    answer(`<aside class="provision-history">History</aside>`);

    await toggle(provision("art_6/par_2"), tag());
    await toggle(provision("art_6"), tag());

    expect(document.querySelectorAll(".provision-history")).toHaveLength(2);

    await toggle(provision("art_6"), tag());

    expect(document.querySelectorAll(".provision-history")).toHaveLength(1);
    expect(occurrence("art_6/par_2").nextElementSibling?.className).toBe("provision-history");
  });

  test("says so if the history does not load", async () => {
    text();
    answer("", false);

    await toggle(provision("art_6/par_2"), tag());

    expect(document.querySelector(".provision-history")?.textContent).toBe(
      "The history of this provision did not load. Try again.",
    );
  });
});

const links = () => /** @type {HTMLElement} */ (document.querySelector("provision-links"));
const content = () => /** @type {HTMLElement} */ (document.querySelector(".text-column"));

describe("link", () => {
  test("gives a listed provision without a tag a link that opens its history", async () => {
    text("art_6/par_1");
    const fetched = answer(`<aside class="provision-history">History</aside>`);

    link(links(), content());
    const made = /** @type {HTMLElement} */ (occurrence("art_6/par_1").querySelector(".provision-link"));
    made.click();
    await vi.waitFor(() => expect(made.getAttribute("aria-expanded")).toBe("true"));

    expect(made.textContent).toBe("▽");
    expect(made.getAttribute("aria-label")).toBe("History of this provision");
    expect(fetched).toHaveBeenCalledWith("/eli/reg/2008/767/2026-11-17/eng/provision/art_6/par_1", expect.anything());
  });

  test("gives no link to a provision that has a tag of its own", () => {
    text("art_6/par_2");

    link(links(), content());

    expect(document.querySelector(".provision-link")).toBeNull();
  });

  test("gives a link to a provision whose tags are all on its occurrences", () => {
    text("art_6");

    link(links(), content());

    expect(occurrence("art_6").querySelector(":scope > .provision-link")).not.toBeNull();
  });

  test("does not link a text two times", () => {
    text("art_6/par_1");

    link(links(), content());
    link(links(), content());

    expect(document.querySelectorAll(".provision-link")).toHaveLength(1);
  });

  test("makes the links again for the list of another day, and closes the histories", () => {
    text("art_6/par_1");
    link(links(), content());
    occurrence("art_6/par_1").insertAdjacentHTML(
      "beforeend",
      `<aside class="provision-history">History</aside>`,
    );

    // The page morphs to another day: the text stays, and the list is that of the new day.
    links().innerHTML = "";
    link(links(), content());

    expect(document.querySelectorAll(".provision-link")).toHaveLength(0);
    expect(document.querySelectorAll(".provision-history")).toHaveLength(0);
  });
});

describe("TextTag", () => {
  test("sets its hover text when connected inside the text of Read", () => {
    text();

    expect(tag().title).toBe("Replaced by 2024/1356");
  });

  test("sets its hover text outside the text of Read, where the page does not list the act", () => {
    document.body.innerHTML = `
      <div>
        <text-tag class="tag" data-act="32017R0815" data-modification="inserted">▼</text-tag>
      </div>`;

    expect(tag().title).toBe("Inserted by 2017/815");
  });

  test("says amended for a modification that has no message", () => {
    document.body.innerHTML = `<text-tag class="tag" data-act="32017R0815" data-modification="moved">▼</text-tag>`;

    expect(tag().title).toBe("Amended by 2017/815");
  });

  test("opens the history of its provision on click", async () => {
    text();
    const fetched = answer(`<aside class="provision-history">History</aside>`);

    tag().click();
    await vi.waitFor(() => expect(tag().getAttribute("aria-expanded")).toBe("true"));

    expect(occurrenceOf(tag())?.id).toBe("art_6/par_2");
    expect(fetched).toHaveBeenCalledTimes(1);
  });

  test("opens the history of its provision on Enter", async () => {
    text();
    const fetched = answer(`<aside class="provision-history">History</aside>`);

    tag().dispatchEvent(new KeyboardEvent("keydown", { key: "Enter" }));
    await vi.waitFor(() => expect(fetched).toHaveBeenCalledTimes(1));
  });
});

/**
 * Puts the text of 2018/2019 of 23 June 2025 on the page, in short: the title, Article 1, the kept
 * deletion of Article 2 with the tag of 2019/2072, and Article 3. Article 4 of a different act
 * holds a deleted point (b) in its point 1, as 767/2008 does.
 *
 * @param {string} [listed] the paths that the page lists as having a history
 */
const deletions = (listed = "") => {
  document.body.innerHTML = `
    <div id="text">
      <provision-links hidden data-href="/eli/reg_impl/2018/2019/2025-06-23/eng/provision">${listed
        .split(" ")
        .filter(Boolean)
        .map((each) => `<span data-provision="${each}"></span>`)
        .join("")}</provision-links>
      <div id="text-1" class="text-column">
        <article class="legal-text">
          <header class="preface"><h1 class="long-title"><span class="norm">Regulation 2018/2019</span></h1></header>
          <div id="art_1" class="occurrence"><h2 class="title">Article 1</h2><p>One.</p></div>
          <div class="deleted" data-deleted="art_2"><text-tag class="tag deleted-article" role="button" tabindex="0" data-act="32019R2072" data-modification="deleted"></text-tag></div>
          <div id="art_3" class="occurrence"><h2 class="title">Article 3</h2><p>Three.</p></div>
          <div id="art_4" class="occurrence"><h2 class="title">Article 4</h2>
            <div id="art_4/pnt_1" class="occurrence"><p>Visa means:</p>
              <div id="art_4/pnt_1/pnt_a" class="occurrence"><p>(a) uniform visa;</p></div>
              <div class="deleted" data-deleted="art_4/pnt_1/pnt_b"><text-tag class="tag deleted-point" role="button" tabindex="0" data-act="32009R0810" data-modification="deleted"></text-tag></div>
            </div>
          </div>
        </article>
      </div>
    </div>`;
};

/**
 * Returns the tag of the page with the class `name`.
 *
 * @param {string} name
 * @returns {HTMLElement}
 */
const tagged = (name) => /** @type {HTMLElement} */ (document.querySelector(`.${name}`));

describe("the history of a deleted provision", () => {
  test("is what the tag of a kept deletion opens, below its block", async () => {
    deletions();
    const fetched = answer(`<aside class="provision-history">History of article 2</aside>`);

    tagged("deleted-article").click();
    await vi.waitFor(() => expect(document.querySelector("aside.provision-history")).not.toBeNull());

    expect(fetched).toHaveBeenCalledWith(
      "/eli/reg_impl/2018/2019/2025-06-23/eng/provision/deleted/art_2",
      expect.anything(),
    );
    const block = /** @type {HTMLElement} */ (document.querySelector("[data-deleted='art_2']"));
    expect(block.nextElementSibling?.textContent).toBe("History of article 2");
    expect(block.nextElementSibling?.getAttribute("data-provision")).toBe("deleted/art_2");
    expect(block.textContent).toBe("");
  });

  test("of a deleted provision in a provision is its own, not the history of the provision around it", () => {
    deletions();

    expect(provisionsOf(tagged("deleted-point")).map((each) => each.path)).toEqual(["deleted/art_4/pnt_1/pnt_b"]);
  });

  test("is one for each deleted provision of a kept deletion, in the order of the text", async () => {
    deletions();
    const block = /** @type {HTMLElement} */ (document.querySelector("[data-deleted='art_2']"));
    block.dataset.deleted = "anx/pnt_6.5.5 anx/pnt_6.5.6";
    const fetched = answer(`<aside class="provision-history">History</aside>`);

    await toggle(provisionsOf(tagged("deleted-article")), tagged("deleted-article"));

    expect(fetched).toHaveBeenCalledTimes(2);
    expect([...document.querySelectorAll(".provision-history")].map((each) => each.getAttribute("data-provision"))).toEqual([
      "deleted/anx/pnt_6.5.5",
      "deleted/anx/pnt_6.5.6",
    ]);
  });

  test("opens and closes with the keyboard", async () => {
    deletions();
    answer(`<aside class="provision-history">History</aside>`);
    const deleted = tagged("deleted-article");

    deleted.dispatchEvent(new KeyboardEvent("keydown", { key: "Enter" }));
    await vi.waitFor(() => expect(document.querySelector("aside.provision-history")).not.toBeNull());
    expect(deleted.getAttribute("aria-expanded")).toBe("true");

    deleted.dispatchEvent(new KeyboardEvent("keydown", { key: " " }));

    expect(document.querySelector(".provision-history")).toBeNull();
    expect(deleted.getAttribute("aria-expanded")).toBe("false");
  });

  test("leaves the sign ▽ to the provision around it, whose tag it is not", () => {
    deletions("art_4/pnt_1");

    link(links(), content());

    expect(occurrence("art_4/pnt_1").querySelector(":scope > .provision-link")).not.toBeNull();
  });
});

describe("the history of the title", () => {
  test("has the sign ▽ where the title has a history and no tag", async () => {
    deletions("title");
    const fetched = answer(`<aside class="provision-history">History of the title</aside>`);

    link(links(), content());
    const made = /** @type {HTMLElement} */ (document.querySelector(".preface > .provision-link"));

    expect(made.textContent).toBe("▽");
    expect(made.getAttribute("aria-label")).toBe("History of the title");

    made.click();
    await vi.waitFor(() => expect(made.getAttribute("aria-expanded")).toBe("true"));
    await vi.waitFor(() => expect(document.querySelector("aside.provision-history")).not.toBeNull());

    expect(fetched).toHaveBeenCalledWith("/eli/reg_impl/2018/2019/2025-06-23/eng/provision/title", expect.anything());
    expect(document.querySelector(".long-title")?.nextElementSibling?.textContent).toBe("History of the title");

    made.click();

    expect(document.querySelector(".provision-history")).toBeNull();
    expect(made.getAttribute("aria-expanded")).toBe("false");
  });

  test("has no sign where the title has a tag: its tag opens the history of the title", () => {
    deletions("title");
    document
      .querySelector(".long-title .norm")
      ?.insertAdjacentHTML(
        "beforeend",
        `<span class="deleted"><text-tag class="tag title-tag" role="button" tabindex="0" data-act="32018D1702" data-modification="deleted"></text-tag></span>`,
      );

    link(links(), content());

    expect(document.querySelector(".provision-link")).toBeNull();
    expect(provisionsOf(tagged("title-tag")).map((each) => each.path)).toEqual(["title"]);
  });

  test("has no sign where the page does not list it", () => {
    deletions();

    link(links(), content());

    expect(document.querySelector(".provision-link")).toBeNull();
  });
});
