// SPDX-License-Identifier: MIT
// @ts-check

import { expect, test } from "vitest";
import { showSelectedAct } from "../../main/resources/static/js/act-detail.js";

test("focuses the swapped detail and returns focus to its opener on Close", () => {
  document.body.innerHTML = `
    <a id="open" href="/eli/example">Open change</a>
    <div data-act-detail-slot>
      <section tabindex="-1" data-act-detail>
        <a data-act-detail-close="open" href="/eli/example#open">Close</a>
      </section>
    </div>`;
  const slot = document.querySelector("[data-act-detail-slot]");
  const panel = document.querySelector("[data-act-detail]");
  const close = document.querySelector("[data-act-detail-close]");
  const opener = document.getElementById("open");
  opener?.dispatchEvent(new CustomEvent("htmx:after:swap", { bubbles: true, detail: { ctx: { target: slot } } }));
  expect(document.activeElement).toBe(panel);
  const event = new MouseEvent("click", { bubbles: true, cancelable: true });
  close?.dispatchEvent(event);
  expect(event.defaultPrevented).toBe(true);
  expect(slot?.childElementCount).toBe(0);
  expect(document.activeElement).toBe(opener);
});

test("focuses the swapped history of a provision and returns focus to its tag on Close", () => {
  document.body.innerHTML = `
    <div class="occurrence">
      <a id="history-3" class="tag" href="/eli/example?history=art_3">▼</a>
      <div id="history-3-slot" data-act-detail-slot>
        <section class="provision-history" tabindex="-1" data-act-detail>
          <h2 class="history-title">History of Article 3</h2>
          <a data-act-detail-close="history-3" href="/eli/example#history-3">Close</a>
        </section>
      </div>
    </div>`;
  const slot = document.getElementById("history-3-slot");
  const tag = document.getElementById("history-3");
  slot?.dispatchEvent(new CustomEvent("htmx:after:swap", { bubbles: true, detail: { ctx: { target: slot } } }));
  expect(document.activeElement).toBe(document.querySelector(".provision-history"));
  document.querySelector("[data-act-detail-close]")?.dispatchEvent(new MouseEvent("click", { bubbles: true, cancelable: true }));
  expect(slot?.childElementCount).toBe(0);
  expect(document.activeElement).toBe(tag);
});

test("takes the open change out of the address when it closes a direct link", () => {
  document.body.innerHTML = `
    <a id="open" href="/eli/example?change=art_1">Open change</a>
    <div id="detail" data-act-detail-slot>
      <section tabindex="-1" data-act-detail>
        <a data-act-detail-close="open" href="/eli/example#open">Close</a>
      </section>
    </div>`;
  history.replaceState(null, "", "/eli/example?change=art_1#detail");
  document.querySelector("[data-act-detail-close]")?.dispatchEvent(new MouseEvent("click", { bubbles: true, cancelable: true }));
  expect(window.location.pathname + window.location.search + window.location.hash).toBe("/eli/example#open");
});

test("takes the open history out of the address after the outline changed the fragment", () => {
  document.body.innerHTML = `
    <a id="open" class="tag" href="/eli/example?with=32026R0449&history=art_1#detail">▼</a>
    <div id="detail" data-act-detail-slot>
      <section tabindex="-1" data-act-detail>
        <a data-act-detail-close="open" href="/eli/example?with=32026R0449#open">Close</a>
      </section>
    </div>`;
  history.replaceState(null, "", "/eli/example?with=32026R0449&history=art_1#art_9");
  document.querySelector("[data-act-detail-close]")?.dispatchEvent(new MouseEvent("click", { bubbles: true, cancelable: true }));
  expect(window.location.pathname + window.location.search + window.location.hash).toBe("/eli/example?with=32026R0449#open");
});

test("keeps an other open detail in the address when a detail closes", () => {
  document.body.innerHTML = `
    <a id="open" class="tag" href="/eli/example?history=art_2#detail">▼</a>
    <div id="detail" data-act-detail-slot>
      <section tabindex="-1" data-act-detail>
        <a data-act-detail-close="open" href="/eli/example#open">Close</a>
      </section>
    </div>`;
  history.replaceState(null, "", "/eli/example?history=art_1#art_9");
  document.querySelector("[data-act-detail-close]")?.dispatchEvent(new MouseEvent("click", { bubbles: true, cancelable: true }));
  expect(window.location.pathname + window.location.search + window.location.hash).toBe("/eli/example?history=art_1#art_9");
});

test("closes an open detail on Escape and returns the focus to its opener", () => {
  document.body.innerHTML = `
    <a id="open" class="tag" href="/eli/example?history=art_3#detail">▼</a>
    <div id="detail" data-act-detail-slot>
      <section tabindex="-1" data-act-detail>
        <a data-act-detail-close="open" href="/eli/example#open">Close</a>
      </section>
    </div>`;
  const panel = document.querySelector("[data-act-detail]");
  if (!(panel instanceof HTMLElement)) throw new Error("No panel");
  panel.focus();
  const event = new KeyboardEvent("keydown", { key: "Escape", bubbles: true, cancelable: true });
  panel.dispatchEvent(event);
  expect(event.defaultPrevented).toBe(true);
  expect(document.getElementById("detail")?.childElementCount).toBe(0);
  expect(document.activeElement).toBe(document.getElementById("open"));
});

test("leaves a Close with a modifier key to the browser", () => {
  document.body.innerHTML = `
    <a id="open" href="/eli/example">Open change</a>
    <div data-act-detail-slot>
      <section data-act-detail><a data-act-detail-close="open" href="/eli/example#open">Close</a></section>
    </div>`;
  const event = new MouseEvent("click", { bubbles: true, cancelable: true, ctrlKey: true });
  document.querySelector("[data-act-detail-close]")?.dispatchEvent(event);
  expect(event.defaultPrevented).toBe(false);
  expect(document.querySelector("[data-act-detail-slot]")?.childElementCount).toBe(1);
});

test("scrolls only the list to its selected act", () => {
  document.body.innerHTML = `
    <aside class="act-acts">
      <ol class="lines"><li><a class="line" aria-current="page">2026/449</a></li></ol>
    </aside>`;
  const list = document.querySelector(".lines");
  const selected = document.querySelector(".line");
  if (!list || !selected) throw new Error("Missing list or selected act");
  Object.defineProperties(list, { scrollHeight: { value: 500 }, clientHeight: { value: 100 } });
  list.getBoundingClientRect = () => new DOMRect(0, 100, 100, 100);
  selected.getBoundingClientRect = () => new DOMRect(0, 340 - list.scrollTop, 100, 50);
  const pageTop = window.scrollY;

  showSelectedAct();
  expect(list.scrollTop).toBe(240);
  expect(window.scrollY).toBe(pageTop);
  showSelectedAct();
  expect(list.scrollTop).toBe(240);
});

const languages = () => {
  document.body.innerHTML = `
    <h1 id="title">Title</h1>
    <details class="act-languages" open>
      <summary>English</summary>
      <ul><li><a id="first" href="/nld">Nederlands</a></li><li><a id="second" href="/fra">Français</a></li></ul>
    </details>
    <button id="outside">Outside</button>`;
  const menu = document.querySelector("details");
  if (!(menu instanceof HTMLDetailsElement)) throw new Error("No details");
  return menu;
};

test("closes the list of languages on Escape and returns the focus to its summary", () => {
  const menu = languages();
  menu.querySelector("a")?.focus();
  menu.querySelector("a")?.dispatchEvent(new KeyboardEvent("keydown", { key: "Escape", bubbles: true }));
  expect(menu.open).toBe(false);
  expect(document.activeElement).toBe(menu.querySelector("summary"));
});

test("keeps the list of languages open while the focus stays in it", () => {
  const menu = languages();
  const first = document.getElementById("first");
  const second = document.getElementById("second");
  first?.dispatchEvent(new FocusEvent("focusout", { bubbles: true, relatedTarget: second }));
  menu.querySelector("ul")?.dispatchEvent(new MouseEvent("click", { bubbles: true }));
  expect(menu.open).toBe(true);
});

test("closes the list of languages when the focus or a click goes outside it", () => {
  const menu = languages();
  document
    .getElementById("second")
    ?.dispatchEvent(new FocusEvent("focusout", { bubbles: true, relatedTarget: document.getElementById("outside") }));
  expect(menu.open).toBe(false);
  menu.open = true;
  document.getElementById("title")?.dispatchEvent(new MouseEvent("click", { bubbles: true }));
  expect(menu.open).toBe(false);
});
