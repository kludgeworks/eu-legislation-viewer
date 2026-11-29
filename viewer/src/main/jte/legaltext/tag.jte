@import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
@import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalRenderer
@param Element node
@param LegalRenderer html
<%-- Shows what amended an occurrence, with the ▼ tag that EUR-Lex uses. The tag is in the margin beside
     the occurrence's number. The tag has no words: it has the act and what the act did as data. Its script says them in its
     hover, in the language of the reader, and a click opens the history of the provision under it
     (<text-tag>, js/tags.js). --%><text-tag class="tag" role="button" tabindex="0" data-act="${node.attribute("amendingAct")}" data-modification="${node.attribute("modification")}"></text-tag>