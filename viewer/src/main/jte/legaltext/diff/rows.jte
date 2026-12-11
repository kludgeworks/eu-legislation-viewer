@import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
@import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalRenderer
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@param Element node
@param LegalRenderer html
<%-- rows of a changed table that are the same in both texts, folded (RowFolds). It spans the table's
     columns. It has no words: <viewer-says> says them in the language of the reader (js/words.js).
     When the reader opens it, htmx loads the rows from its address and puts them in its
     place. --%><tr class="rows-fold"><td colspan="${node.attribute("columns")}"><button type="button" hx-get="${node.attribute("href")}" hx-target="closest tr" hx-swap="outerHTML"><viewer-says data-key="${Words.scriptKey("fold.rows")}" data-rows="${node.attribute("rows")}"></viewer-says><span class="rows-show"> · <u><viewer-says data-key="${Words.scriptKey("fold.rows.show")}"></viewer-says></u></span></button></td></tr>