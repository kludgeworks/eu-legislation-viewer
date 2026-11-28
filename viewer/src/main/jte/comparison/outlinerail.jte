@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.OutlineView
@param Words words
@param OutlineView outline
@param int total
<%-- Shows the rail that a comparison's outline collapses to. It shows only while the outline is
     collapsed. "Outline" is set vertically, then the number of differences, then one link for each
     subdivision with differences, with its count (one for each section in a one-subdivision comparison). Thus the
     rail still works as a map. js/outline.js marks the subdivision in view. --%>
<div class="rail-map">
  <span class="rail-label">${words.say("outline.label")}</span>
  <span class="rail-total" title="${words.text(Message.of("outline.count").with("count", total))}">${total}</span>
  @for(var entry : outline.rail())
    <a class="stop" href="${entry.href()}" data-first="${entry.first()}" title="${words.text(entry.title())}"><span>${words.say(entry.label())}</span><b class="stop-count">${entry.count()}</b></a>
  @endfor
</div>
