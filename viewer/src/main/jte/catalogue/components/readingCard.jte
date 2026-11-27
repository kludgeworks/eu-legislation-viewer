@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ReadingCard
@import gg.jte.support.ForSupport
@param Words words
@param ReadingCard reading
<%-- The Reading card: the law on the day the reader asked for (ReadingCard). The day is the
     headline. Under it: which version that is and how long it applied, what made it, and the
     status lines where the text is not the law on the day. One line is for one act: the act, its
     state on the day, the date and the count of provisions. An amending act is a link to its page.
     Three lines show, and "Show all" opens the others. Then the consolidated CELEX of the version,
     small, with a copy button. Before the first version of the act there is no version: a dash
     stands for it. The day control (day.jte) asks for the law on another day. --%>
<section class="selection" aria-label="${words.text("read.card.label")}">
  <article class="reading-card">
    <span class="kind">${words.say("read.card.kind")}</span>
    <span class="asked">${words.say(Message.of("date.plain").with("day", reading.day()))}</span>
    @if(!reading.version().isEmpty())
      <span class="version">@for(var part : ForSupport.of(reading.version()))${words.say(part.get())}@if(!part.isLast()) · @endif@endfor</span>
      <span class="maker" title="${reading.published()}">${words.say(reading.made())}</span>
    @else
      <span class="version">—</span>
    @endif
    @if(reading.status().size() > 0)
      <div id="status" class="divergences" role="note">
        <p class="lead">${words.say(Message.of("status.on").with("day", reading.day()))}</p>
        @for(var line : reading.status().lines())
          @template.catalogue.components.statusLine(words = words, line = line)
        @endfor
        @if(!reading.status().more().isEmpty())
          <details class="rest">
            <summary class="all">${words.say(Message.of("status.showAll").with("count", reading.status().size()))}</summary>
            @for(var line : reading.status().more())
              @template.catalogue.components.statusLine(words = words, line = line)
            @endfor
          </details>
        @endif
      </div>
    @endif
    @if(reading.celex() != null)
      <copy-text class="celex" data-text="${reading.celex()}"><a class="mono source" href="${reading.eurLex()}" rel="external">${reading.celex()}<span aria-hidden="true"> ↗</span><span class="visually-hidden"> ${words.say("journal.opens")}</span></a> <button type="button" class="link">${words.say("read.card.copy")}</button></copy-text>
    @endif
    @template.catalogue.day(day = reading.picker(), words = words)
  </article>
</section>
