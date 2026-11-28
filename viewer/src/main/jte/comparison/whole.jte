@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SidenotePieces
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.OutlineView
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.ControlsView
@import java.util.List
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@param Words words
@param DifferencesView differences
@param OutlineView outline
@param gg.jte.Content text
@param SidenotePieces pieces
@param List<ControlsView.ViewLink> views
@param ControlsView.Legend legend
<%-- Shows a comparison's Whole text view. The controls come first. Then the text shows every
     provision of the later text (text). Each provision that differs shows its edits in place, with a
     number and its sidenote. A deleted provision shows where it was. The later text's outline is
     beside the view, with a count of differences for each occurrence. --%>
<div class="outlined">
<act-outline>
<nav class="outline counted" aria-label="${words.text("outline.label")}">
  @template.comparison.outlinehead(words = words, total = differences.numbers().size())
  @template.comparison.outlinerail(words = words, outline = outline, total = differences.numbers().size())
  @template.comparison.outline(words = words, entries = outline.entries())
</nav>
</act-outline>
<div class="differences" data-view="whole">
  @template.comparison.sidenotepieces(words = words, pieces = pieces)
  @template.comparison.components.controls(words = words, differences = differences, views = views, legend = legend)
  <div class="book whole-text">${text}</div>
</div>
</div>
