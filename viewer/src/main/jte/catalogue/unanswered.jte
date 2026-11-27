@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HomeView
@param HomeView.Unanswered unanswered
@param dev.groknull.kludgeworks.eu.legislation.viewer.site.Words words
<%-- Says that the lookup of an act did not finish: the Publications Office did not answer in time,
     or the connection failed. Try again searches again, which looks the act up again. The act is
     also on EUR-Lex. The home page shows it when the lookup fails, and keeps it in a template
     while the lookup runs, for js/loading.js to show if the request times out. --%>
<section class="failure-panel fault" role="alert" aria-labelledby="lookup-failed">
  <div class="top">
    <h2 id="lookup-failed" class="what">${words.say("lookup.unanswered.heading")}</h2>
    <p class="meaning">${words.say("lookup.unanswered.words")}</p>
  </div>
  <div class="choices">
    <a class="button" href="${unanswered.again()}">${words.say("failure.retry")}</a>
    <a href="${unanswered.eurLex()}" rel="external">${words.say("failure.action.eurLex")}<span aria-hidden="true"> ↗</span><span class="visually-hidden"> ${words.say("journal.opens")}</span></a>
  </div>
</section>
