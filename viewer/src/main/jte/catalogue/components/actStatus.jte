@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
@import java.time.LocalDate
@import java.util.List
@param Words words
@param LocalDate day
@param List<Message> state
@param String read
<%-- The state of an act itself on a day, in one line: the day, one sentence for each message, and
     a link to the law on that day. --%>
<p class="act-status"><b>${words.say(Message.of("history.on").with("day", day))}</b> @for(var sentence : state)${words.say(sentence)} @endfor<a href="${read}" data-view="read">${words.say("history.read")}</a></p>
