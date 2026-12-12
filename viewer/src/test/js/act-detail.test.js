// SPDX-License-Identifier: MIT
// @ts-check

import { expect, test } from "vitest";
// The script registers its event listeners when it loads.
// oxlint-disable-next-line import/no-unassigned-import
import "../../main/resources/static/js/act-detail.js";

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
