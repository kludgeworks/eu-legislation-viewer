@param String eli
@param dev.groknull.kludgeworks.eu.legislation.viewer.site.Words words
<%-- Says that no act has the address: the Publications Office has no act with the ELI. The act's
     page shows it when the lookup ends so, with 404 when it is loaded again. --%>
<section class="failure-panel" role="alert" aria-labelledby="no-act">
  <div class="top">
    <h2 id="no-act" class="what">${words.say("lookup.missing.heading")}</h2>
    <p class="meaning">${words.say(dev.groknull.kludgeworks.eu.legislation.viewer.site.Message.of("lookup.missing.words").with("eli", eli))}</p>
  </div>
  <div class="choices">
    <a class="button" href="/">${words.say("lookup.missing.find")}</a>
  </div>
</section>
