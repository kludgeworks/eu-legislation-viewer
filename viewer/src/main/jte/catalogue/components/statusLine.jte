@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ReadingCard
@import gg.jte.support.ForSupport
@param Words words
@param ReadingCard.Line line
<%-- One status line of the Reading card, about one act: the act, as a link to its page if it is an
     amending act, then one sentence for each message. --%>
<p class="line"><b class="act">@if(line.href() != null)<a class="page" href="${line.href()}">${line.act()}</a>@else${line.act()}@endif</b> @for(var sentence : ForSupport.of(line.words()))${words.say(sentence.get())}@if(!sentence.isLast()) @endif@endfor</p>
