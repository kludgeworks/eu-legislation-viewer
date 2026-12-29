// SPDX-License-Identifier: MIT

const slotSelector = "[data-act-detail-slot]";

/** Brings the selected act into view inside its list. */
export function showSelectedAct() {
  const list = document.querySelector(".act-acts .lines");
  const selected = list?.querySelector(".line[aria-current]");
  if (!list || !selected || list.scrollHeight <= list.clientHeight) return;
  const view = list.getBoundingClientRect();
  const item = selected.getBoundingClientRect();
  if (item.top < view.top || item.bottom > view.bottom) list.scrollTop += item.top - view.top;
}

/** @param {Element | null} slot */
function focusDetail(slot) {
  const panel = slot?.querySelector("[data-act-detail]");
  if (panel instanceof HTMLElement) panel.focus();
}

document.addEventListener("htmx:after:swap", (event) => {
  if (!(event instanceof CustomEvent)) return;
  const slot = event.detail?.ctx?.target;
  if (slot instanceof HTMLElement && slot.matches(slotSelector)) {
    focusDetail(slot);
  } else {
    showSelectedAct();
  }
});

document.addEventListener("click", (event) => {
  if (event.defaultPrevented || event.button || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return;
  if (!(event.target instanceof Element)) return;
  const close = event.target.closest("[data-act-detail-close]");
  if (!(close instanceof HTMLAnchorElement)) return;
  const opener = document.getElementById(close.dataset.actDetailClose ?? "");
  const slot = close.closest(slotSelector);
  if (!slot || !opener) return;
  event.preventDefault();
  slot.replaceChildren();
  opener.focus();
  // Remove the server-rendered detail from the address when closing a direct link. The outline
  // can change the fragment, so the query of the opener also names the detail.
  if (window.location.hash === "#" + slot.id || (opener instanceof HTMLAnchorElement && opens(opener.href))) {
    history.replaceState(history.state, "", close.href);
  }
});

/**
 * Returns whether the address of the page names the detail that {@code href} opens.
 * @param {string} href
 */
function opens(href) {
  const detail = new URL(href, window.location.href).searchParams;
  const page = new URLSearchParams(window.location.search);
  const keys = ["change", "history"];
  return keys.some((key) => page.has(key)) && keys.every((key) => detail.get(key) === page.get(key));
}

const languagesSelector = "details.act-languages";

/** @param {EventTarget | null} target */
const openLanguages = (target) => {
  const menu = target instanceof Element ? target.closest(languagesSelector) : null;
  return menu instanceof HTMLDetailsElement && menu.open ? menu : null;
};

// The list of languages is a native details element. It closes on Escape, with the focus on its
// summary, and when the focus or a click goes to a place outside it. Escape in an open change or
// history closes it as its Close does.
document.addEventListener("keydown", (event) => {
  if (event.key !== "Escape" || event.defaultPrevented) return;
  const menu = openLanguages(event.target);
  if (menu) {
    menu.open = false;
    menu.querySelector("summary")?.focus();
    return;
  }
  const slot = event.target instanceof Element ? event.target.closest(slotSelector) : null;
  const close = slot?.querySelector("[data-act-detail-close]");
  if (!(close instanceof HTMLAnchorElement)) return;
  event.preventDefault();
  close.click();
});

document.addEventListener("focusout", (event) => {
  const menu = openLanguages(event.target);
  if (menu && event.relatedTarget instanceof Node && !menu.contains(event.relatedTarget)) menu.open = false;
});

document.addEventListener("click", (event) => {
  for (const menu of document.querySelectorAll(`${languagesSelector}[open]`)) {
    if (!(event.target instanceof Node && menu.contains(event.target)) && menu instanceof HTMLDetailsElement) {
      menu.open = false;
    }
  }
});

const hashTarget = document.getElementById(window.location.hash.slice(1));
if (hashTarget?.matches(slotSelector)) focusDetail(hashTarget);
showSelectedAct();
