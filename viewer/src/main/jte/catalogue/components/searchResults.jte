@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HomePage
@param Words words
@param HomePage.Results results
<%-- The results of a search for acts by the words of their title. The head has what was searched
     for and the filters by kind of act: one of them is on. Each result shows the CELEX number and
     the kind of the act, its title, and the pages that it goes to. The first line of the title, up
     to its date, is the link to the first of these pages. Under the results are the range of the
     acts that the page shows, and the links to the page before and the page after. --%>
<section class="search-results" aria-labelledby="results-head">
  <div class="head">
    <h2 class="heading" id="results-head">${words.say(results.heading())}</h2>
    <nav class="filters" aria-label="${words.text("search.filters.label")}">
      @for(var filter : results.filters())
        <a class="filter" href="${filter.href()}" aria-current="${filter.on() ? "page" : null}">${words.say(filter.label())}</a>
      @endfor
    </nav>
  </div>
  @if(results.rows().isEmpty())
    <p class="none">${words.say("search.none")}</p>
  @endif
  @for(var row : results.rows())
    <article class="result">
      <header class="celex">${row.celex()}<span class="kind">${words.say(row.kind())}</span></header>
      <div class="act">
        @if(row.href() != null)<a class="title" href="${row.href()}">${row.head()}</a>@else<span class="title">${row.head()}</span>@endif
        @if(row.rest() != null)<p class="rest">${row.rest()}</p>@endif
        @for(var go : row.goes())
          <a class="to" href="${go.href()}">${words.say(go.label())}<span aria-hidden="true"> →</span></a>
        @endfor
      </div>
    </article>
  @endfor
  @if(!results.rows().isEmpty() || results.previous() != null)
    <div class="more">
      <span>${words.say(results.range())}</span>
      <span class="pages">
        @if(results.previous() != null)<a href="${results.previous().href()}"><span aria-hidden="true">‹ </span>${words.say(results.previous().label())}</a>@endif
        @if(results.next() != null)<a href="${results.next().href()}">${words.say(results.next().label())}<span aria-hidden="true"> ›</span></a>@endif
      </span>
    </div>
  @endif
</section>
