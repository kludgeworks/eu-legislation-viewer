@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.OutlineView.Branch
@param Words words
@param Branch entry
<%-- Shows the differences in an occurrence's points as rows of the outline, one level below the occurrence:
     a dot, the point's own num, and the number of the difference in grey. Each row jumps to its
     difference. --%>
@if(!entry.rows().isEmpty())
  <ul class="entries rows">
    @for(var row : entry.rows())
      <li class="entry"><a class="goto" href="#difference-${row.number()}" aria-label="${words.text(row.said())}"><span class="label">${words.say(row.label())}</span><span></span><span class="n">${row.number()}</span></a></li>
    @endfor
  </ul>
@endif
