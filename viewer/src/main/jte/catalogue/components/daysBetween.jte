@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
@import java.time.LocalDate
@param Words words
@param LocalDate first
@param LocalDate day
@param Message said
@param String compare
<%-- The two days of a history: the days, how many amending acts changed the act between them, and
     a button that opens the comparison of the two days. Without an address (compare is null), it
     has no button: the act has no text on the first day. --%>
<div class="days-between">
  <p class="said"><b>${words.say(Message.of("history.between.days").with("first", first).with("day", day))}</b> ${words.say(said)}</p>
  @if(compare != null)<a class="button" href="${compare}" data-view="differences">${words.say("history.between.compare")}</a>@endif
</div>
