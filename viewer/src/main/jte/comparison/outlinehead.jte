@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@param Words words
@param int total
<%-- Shows the head of a comparison's outline. It says what the outline lists. A button collapses
     the outline to a rail of the subdivisions with their counts. Under the head, js/outline.js shows the
     difference that the reader is at, and updates it as they read. Example: "Difference 663 of
     1,828 · Annex IV". The ↑ and ↓ links go to the difference before and after. Both lines stay at
     the top of the outline as it scrolls. --%>
<div class="outline-top">
<p class="outline-head"><span class="word">${words.say("outline.label")}</span><span class="word">${words.say("outline.differences")}</span><button type="button" class="outline-rail" aria-pressed="false" aria-label="${words.text("outline.collapse")}" title="${words.text("outline.collapse")}">⇤</button></p>
@if(total > 0)
  <p class="outline-follow" data-total="${total}"><span class="where">${words.say(Message.of("outline.count").with("count", total))}</span><a href="#difference-1" class="move up" aria-label="${words.text("differences.previous")}">↑</a><a href="#difference-1" class="move down" aria-label="${words.text("differences.next")}">↓</a></p>
@endif
</div>
