@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.AmendingPage
@import java.time.LocalDate
@import java.util.List
@param Words words
@param LocalDate day
@param List<Message> state
@param AmendingPage.Clause clause
<%-- The state of one amending act on a day, in one line: the day, then one sentence for each
     message. Where the data does not give the day from which the act applies, the line ends with a
     link to the article that sets the day, on EUR-Lex. --%>
<p class="amending-status"><b>${words.say(Message.of("history.on").with("day", day))}</b>@for(var sentence : state) ${words.say(sentence)}@endfor@if(clause != null) <a href="${clause.href()}" rel="external">${words.say(clause.label())}<span aria-hidden="true"> ↗</span><span class="opens"> ${words.say("journal.opens")}</span></a>@endif</p>
