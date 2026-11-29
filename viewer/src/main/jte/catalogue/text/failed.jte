@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.FailureView
@param FailureView failure
@param dev.groknull.kludgeworks.eu.legislation.viewer.site.Words words
<%-- Shows why the text could not be made, in the place of the text: the failure panel
     (components/failurePanel.jte). --%>
<div id="text" class="text-slot">
  @template.catalogue.components.failurePanel(failure = failure, words = words)
</div>
