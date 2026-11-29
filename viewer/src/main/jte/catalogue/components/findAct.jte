@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
@param Words words
@param String typed
@param Message examples
<%-- The Find an act box of the home page: one field for the words of a title, a CELEX number or
     an ELI, with what the reader typed in it, and a line of examples. Each example is a link that
     searches for it. The field has the focus when the page opens with nothing typed. --%>
<form class="find-act" method="get" action="/" role="search">
  <label class="label" for="q">${words.say("site.find.label")}</label>
  <div class="field"><input class="box" id="q" name="q" type="search" value="${typed}" placeholder="${words.text("site.find.hint")}" autofocus="${typed.isEmpty()}"><button class="go" type="submit">${words.say("home.find.go")}</button></div>
  <p class="examples">${words.say(examples)}</p>
</form>
