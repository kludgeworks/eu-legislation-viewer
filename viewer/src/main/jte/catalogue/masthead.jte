@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.MastheadView
@param MastheadView masthead
@param dev.groknull.kludgeworks.eu.legislation.viewer.site.Words words
<%-- Shows the head of an act's page. MastheadView supplies the data. The act's title shows in
     English up to its date, and the rest of the title shows under it. Then come the act's ELI and
     CELEX, as quiet links to EUR-Lex (↗).
     The language switch, "Text: English ▾", changes only the language of the act's text; the
     viewer's own labels stay in English. It is a details element. It lists the 24 EU languages in the EU's order. Each
     language links to the same page in that language. The page's language is bold. A language that
     a version on the page is not in is greyed, and its hover says why.
     The mode switch marks the current mode and links to the other mode: the history and Read.
     No tab opens Compare. On the Compare page, the two tabs are links. The label of the history is "Amending acts", with their number. Where the act has
     no amending act and has corrigenda, the label has the number of corrigenda also. It is not a link if
     the act has no amending act and no corrigendum: its hover says so. While the act is being
     prepared, neither mode is a link.
     Once the act is prepared, the head listens for notices that the act changed while the page is
     open (hx-sse:connect): a newer version, or a text republished. htmx swaps a notice in for the
     empty one (hx-partial). The page itself does not change. --%>
<header class="act-head">
  <div>
    <h1 class="name" lang="${masthead.titleLanguage()}">${masthead.title()}</h1>
    @if(masthead.subject() != null)<p class="subject" lang="${masthead.titleLanguage()}">${masthead.subject()}</p>@endif
    <div class="ids">
      <a class="mono id" href="${masthead.eliHref()}" rel="external" title="${words.text("mast.eli")}">${masthead.eli()}<span class="arrow" aria-hidden="true"> ↗</span></a>
      <a class="mono id" href="${masthead.celexHref()}" rel="external" title="${words.text("mast.celex")}">${masthead.celex()}<span class="arrow" aria-hidden="true"> ↗</span></a>
      <details class="lang">
        <summary class="current" aria-label="${words.text(dev.groknull.kludgeworks.eu.legislation.viewer.site.Message.of("mast.language.label").with("language", masthead.language()))}"><span class="label">${words.say("mast.language.text")}</span> ${masthead.language()} ▾</summary>
        <div class="menu">
          <ul class="choices">
            @for(var choice : masthead.languages())
              @if(choice.href() != null)
                <li><a class="choice" href="${choice.href()}" lang="${choice.iso()}" hreflang="${choice.iso()}" aria-current="${choice.current() ? "page" : null}">${choice.name()}</a></li>
              @else
                <li><span class="missing" lang="${choice.iso()}" title="${words.text(choice.missing())}" aria-disabled="true">${choice.name()}</span></li>
              @endif
            @endfor
          </ul>
        </div>
      </details>
    </div>
  </div>
  <nav class="mode" aria-label="${words.text("mast.mode")}">
    @if(masthead.preparing())
      <span class="tab" aria-current="${masthead.history() == null ? "page" : null}" aria-disabled="true">${words.say(masthead.historyLabel())}</span>
      <span class="tab" aria-current="${masthead.read() == null ? "page" : null}" aria-disabled="true">${words.say("mast.read")}</span>
    @else
      @if(masthead.history() == null)<span class="tab" aria-current="page">${words.say(masthead.historyLabel())}</span>@elseif(masthead.historyEmpty())<span class="tab" aria-disabled="true" title="${words.text("mast.history.empty")}">${words.say(masthead.historyLabel())}</span>@else<a class="tab" href="${masthead.history()}" data-view="history">${words.say(masthead.historyLabel())}</a>@endif
      @if(masthead.read() != null)<a class="tab" href="${masthead.read()}" data-view="read">${words.say("mast.read")}</a>@else<span class="tab" aria-current="page">${words.say("mast.read")}</span>@endif
    @endif
  </nav>
</header>
@if(masthead.notices() != null)
  <div id="notice" hidden></div>
  <div hx-sse:connect="${masthead.notices()}" hidden></div>
@endif
