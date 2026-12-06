@import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
@import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalRenderer
@param Element node
@param LegalRenderer html
<%-- Shows only the tag of what an amendment deleted, as EUR-Lex does. Read mode does not show the
     change. Compare mode does. The tag is a block's own tag, or it is made from the deleting
     act's own attributes. A kept deletion that holds occurrences has their eIds as data
     (data-deleted): its tag opens the history of each deleted provision below the block
     (js/tags.js). --%>@if(html.has(node, "tag"))!{var deleted = html.deletedOccurrences(node);}<div class="deleted" data-deleted="${deleted.isEmpty() ? null : deleted}">${html.children(node, "tag")}</div>@else<span class="deleted"><text-tag class="tag" role="button" tabindex="0" data-act="${node.attribute("amendingAct")}" data-modification="${node.attribute("modification")}"></text-tag></span>@endif