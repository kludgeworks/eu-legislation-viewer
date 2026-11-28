@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress
@import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline.Entry
@import java.util.List
@param Words words
@param List<Entry> entries
@param CompareAddress page
<%-- Shows the outline of an annex inserted whole: its occurrences, without their text, each linking to
     its place in Read in the version at the To end. An occurrence with no headed occurrences in it says so. --%>
@if(entries.isEmpty())
  <p class="status">${words.say("annex.outline.none")}</p>
@else
<ul class="annex-outline">
  @for(var entry : entries)
    !{var label = (entry.num() + " " + entry.heading()).strip();}
    <li>@if(entry.eId().isEmpty())${label.isEmpty() ? entry.kind() : label}@else<a href="${page.read(entry.eId())}">${label.isEmpty() ? entry.kind() : label}</a>@endif
      @if(!entry.entries().isEmpty())@template.comparison.annexoutline(words = words, entries = entry.entries(), page = page)@endif
    </li>
  @endfor
</ul>
@endif
