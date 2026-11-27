@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Publication
@param Words words
@param String href
@param Publication.Journal journal
<%-- A link to an act on EUR-Lex. It says the Official Journal reference of the act, or "EUR-Lex" if
     the data does not give the reference. It is quiet, with a small arrow. --%><a class="journal-link" href="${href}" rel="external">@if(journal != null)${journal.reference()}@else${words.say("journal.none")}@endif<span aria-hidden="true"> ↗</span><span class="opens"> ${words.say("journal.opens")}</span></a>
