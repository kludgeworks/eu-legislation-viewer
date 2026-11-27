@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ActLookupView
@param ActLookupView lookup
@param boolean missing
@param dev.groknull.kludgeworks.eu.legislation.viewer.site.Words words
<%-- Makes the message of the lookup's stream when the lookup ends without the act. It replaces the
     waiting panel, and the stream in it (hx-partial): no act has the address, or the Publications
     Office did not answer. --%>
<hx-partial hx-target="#act-lookup" hx-swap="outerHTML">@if(missing)@template.catalogue.actlookup.missing(eli = lookup.eli(), words = words)@else@template.catalogue.unanswered(unanswered = lookup.unanswered(), words = words)@endif</hx-partial>
