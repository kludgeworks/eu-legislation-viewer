// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.browser;

import com.microsoft.playwright.Page;
import java.util.Objects;

final class PageCounts {
  private PageCounts() {}

  /**
   * Counts text lines in the first screen above the top edge of the legal text.
   *
   * <p>Start at the top of the page. Wait for fonts. Use each visible text box that overlaps the
   * part of the viewport above the legal text. Take the boxes from top to bottom. Boxes with a
   * shared vertical span form one line. Count wrapped lines one by one. Omit the legal text and the
   * viewer's text for screen readers.
   */
  static int linesBefore(Page page, String legalTextSelector) {
    var lines =
        page.evaluate(
            """
            async selector => {
              await document.fonts.ready;
              if (window.scrollY !== 0 || window.scrollX !== 0) {
                throw new Error('Count lines from the top of the page');
              }
              const targets = document.querySelectorAll(selector);
              if (targets.length !== 1 || !targets[0].getClientRects().length) {
                throw new Error('Select one legal text with a layout box: ' + selector);
              }
              const target = targets[0];
              const limit = Math.min(innerHeight, target.getBoundingClientRect().top);
              if (limit <= 0) return 0;
              const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
              const range = document.createRange();
              const boxes = [];
              for (let node = walker.nextNode(); node; node = walker.nextNode()) {
                const text = node.data;
                if (!text.trim() || target.contains(node)) continue;
                let element = node.parentElement;
                if (element.closest('.visually-hidden')) continue;
                if (getComputedStyle(element).visibility !== 'visible') continue;
                while (getComputedStyle(element).display === 'contents') {
                  element = element.parentElement;
                }
                if (!element.checkVisibility({opacityProperty: true})) continue;
                range.setStart(node, text.length - text.trimStart().length);
                range.setEnd(node, text.trimEnd().length);
                for (const rect of range.getClientRects()) {
                  if (rect.height > 0 && rect.top < limit && rect.bottom > 0
                      && rect.width > 0 && rect.left < innerWidth && rect.right > 0) {
                    boxes.push(rect);
                  }
                }
              }
              boxes.sort((a, b) => a.top - b.top || a.bottom - b.bottom);
              let lines = 0;
              let bottom = -Infinity;
              for (const box of boxes) {
                if (box.top >= bottom) {
                  lines++;
                  bottom = box.bottom;
                } else {
                  bottom = Math.min(bottom, box.bottom);
                }
              }
              return lines;
            }
            """,
            legalTextSelector);
    return ((Number) Objects.requireNonNull(lines)).intValue();
  }

  /** Counts all elements that match the selector. */
  static int elements(Page page, String selector) {
    return page.locator(selector).count();
  }
}
