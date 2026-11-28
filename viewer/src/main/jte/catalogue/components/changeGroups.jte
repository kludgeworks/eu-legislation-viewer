@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.AmendingPage
@import java.util.List
@param Words words
@param List<AmendingPage.Group> groups
<%-- The groups of the changes of an amending act: the changes that apply from the same day. Each
     group is a link that limits the page to its changes, with their number. The first group is all
     the changes, and removes the limit. Amber is only on a group that does not apply on the day. A
     group whose day the data does not give has a broken outline. --%>
<nav class="change-groups" aria-label="${words.text("amending.groups.label")}">
  @for(var group : groups)
    <a class="group" data-tone="${group.tone()}" href="${group.href()}" aria-current="${group.on() ? "true" : null}">${words.say(group.label())}<span class="count">${group.count()}</span></a>
  @endfor
</nav>
