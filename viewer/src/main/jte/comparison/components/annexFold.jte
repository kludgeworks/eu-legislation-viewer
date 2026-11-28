@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView
@param Words words
@param DifferencesView.Shown shown
@param CompareAddress page
<%-- Shows an annex inserted whole as a box that says how many provisions it has, with three ways
     to see it: its outline, which loads the annex's occurrences without their text; the annex itself,
     which loads it from the address of its difference; and the annex on its own in Read, in the
     version at the To end. The outline and the annex open in place, under the box. The annex is
     not sent until the reader asks: one annex can be tens of MB. --%>
!{var eId = shown.difference().eId();}
<div class="annex-fold">
  <p class="head"><span class="size">${words.say(Message.of("annex.inserted").with("size", shown.size()))}</span>
    · <button type="button" class="link" hx-get="${page.outline(eId)}" hx-target="next .fold-text" hx-swap="innerHTML">${words.say("annex.outline")}</button>
    · <button type="button" class="link" hx-get="${shown.fragment(page)}" hx-target="next .fold-text" hx-swap="innerHTML">${words.say("annex.here")}</button>
    · <a href="${page.read(eId)}">${words.say("annex.read")}</a></p>
  <div class="fold-text"></div>
</div>
