// SPDX-License-Identifier: MIT

const slotSelector = "[data-act-detail-slot]";

/** @param {Element | null} slot */
function focusDetail(slot) {
  const panel = slot?.querySelector("[data-act-detail]");
  if (panel instanceof HTMLElement) panel.focus();
}

document.addEventListener("htmx:after:swap", (event) => {
  if (!(event instanceof CustomEvent)) return;
  const slot = event.detail?.ctx?.target;
  if (slot instanceof HTMLElement && slot.matches(slotSelector)) focusDetail(slot);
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
  // Remove the server-rendered detail from the address when closing a direct link.
  if (window.location.hash === "#" + slot.id) history.replaceState(history.state, "", close.href);
});

const hashTarget = document.getElementById(window.location.hash.slice(1));
if (hashTarget?.matches(slotSelector)) focusDetail(hashTarget);
