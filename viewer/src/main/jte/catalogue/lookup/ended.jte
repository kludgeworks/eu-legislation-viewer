@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.Unanswered
@param Unanswered unanswered
@param dev.groknull.kludgeworks.eu.legislation.viewer.site.Words words
@param dev.groknull.kludgeworks.eu.legislation.viewer.site.Message none = null
<%-- Makes the message of the home page's lookup stream when the lookup ends without the act. It
     replaces the looking panel, and the stream in it (hx-partial): the line that no act has the
     CELEX number or ELI (none), or that the Publications Office did not answer. --%>
<hx-partial hx-target="#looking" hx-swap="outerHTML">@if(none != null)<p class="none" role="status">${words.say(none)}</p>@else@template.catalogue.unanswered(unanswered = unanswered, words = words)@endif</hx-partial>
