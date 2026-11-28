@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.ControlsView
@import java.util.List
@param Words words
@param DifferencesView differences
@param List<ControlsView.ViewLink> views
@param ControlsView.Legend legend
<%-- Shows a comparison's controls. There is one link for each view: Differences, Whole text and
     Synopsis. The view that shows is marked current. Then the controls say how many provisions
     differ. If one act made every difference, the summary names it.
     At the end, a legend says what the edits on the page mean: it lists only the kinds that the
     page shows. --%>
<div class="controls">
  <nav class="views" aria-label="${words.text("differences.views")}">
    @for(var view : views)
      <a class="view" href="${view.href()}" data-view="${view.code()}" aria-current="${view.on() ? "page" : null}">${words.say(view.label())}</a>
    @endfor
  </nav>
  <b>${words.say(differences.count())}</b>
  @if(legend.by() != null)<span class="by">${words.say(Message.of("differences.by").with("act", legend.by()))}</span>@endif
  @if(legend.inserted() || legend.deleted() || legend.corrected())<span class="legend" aria-label="${words.text("differences.legend")}">@if(legend.inserted())<ins class="diff">${words.say("differences.legend.inserted")}</ins>@endif @if(legend.deleted())<del class="diff">${words.say("differences.legend.deleted")}</del>@endif @if(legend.corrected())<span class="corrected"><ins class="diff">${words.say("differences.legend.corrigendum")}</ins></span>@endif</span>@endif
</div>
