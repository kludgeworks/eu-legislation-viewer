@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.FailureView
@param FailureView failure
@param dev.groknull.kludgeworks.eu.legislation.viewer.site.Words words
<%-- The failure panel: why the viewer cannot show a text, in the place of the text (FailureView). It
     says what happened and which text it is. It offers only the actions that can help. Try again
     posts to the page. The post is boosted, as the links of the page are. The page answers with
     itself again, which shows the act as preparing once more. --%>
<section class="failure-panel${failure.fault() ? " fault" : ""}" aria-labelledby="failure">
  <div class="top">
    <h2 id="failure" class="what">${words.say(failure.heading())}</h2>
    <p class="meaning">${words.say(failure.words())}</p>
  </div>
  @if(!failure.facts().isEmpty())
    <dl class="facts">
      @for(var fact : failure.facts())
        <dt class="term">${words.say(fact.term())}</dt><dd class="detail">${words.say(fact.detail())}</dd>
      @endfor
    </dl>
  @endif
  <div class="choices">
    @if(failure.retry() != null)
      <form class="again" method="post" action="${failure.retry()}"><button class="retry" type="submit">${words.say("failure.retry")}</button></form>
    @endif
    @for(var action : failure.actions())
      <a class="${action.button() ? "button" : null}" href="${action.href()}" rel="${action.external() ? "external" : null}">${words.say(action.label())}@if(action.external())<span aria-hidden="true"> ↗</span><span class="visually-hidden"> ${words.say("journal.opens")}</span>@endif</a>
    @endfor
  </div>
  @if(failure.reference() != null)
    <p class="report">${words.say(dev.groknull.kludgeworks.eu.legislation.viewer.site.Message.of("failure.reference").with("reference", new dev.groknull.kludgeworks.eu.legislation.viewer.site.Code(failure.reference())))}</p>
  @endif
</section>
