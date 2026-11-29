@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HandbookContents
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@param Words words
@param HandbookContents contents
<%-- The contents beside a page of reference (HandbookContents): the sections of the About page,
     then the sections of the documentation of the API, with its resources and its problem types.
     A link to the page itself is #name. The contents mark the section that the reader is in
     (page-contents, js/outline.js). --%>
<nav class="handbook-contents" aria-label="${words.text("handbook.contents")}">
  <h2 class="group">${words.say("about.heading")}</h2>
  <ul class="list">
    <li><a class="entry" href="${contents.about()}#what">${words.say("about.what.heading")}</a></li>
    <li><a class="entry" href="${contents.about()}#privacy">${words.say("about.privacy.heading")}</a></li>
    <li><a class="entry" href="${contents.about()}#build">${words.say("about.build.heading")}</a></li>
  </ul>
  <h2 class="group">${words.say("api.heading")}</h2>
  <ul class="list">
    <li><a class="entry" href="${contents.docs()}#conventions">${words.say("api.conventions")}</a></li>
    <li class="holder"><a class="entry" href="${contents.docs()}#resources">${words.say("api.resources")}</a>
      <ul class="list sub">
        @for(var resource : contents.resources())
          <li><a class="entry" href="${contents.docs()}#${resource.id()}">${resource.title()}</a></li>
        @endfor
      </ul>
    </li>
    <li class="holder"><a class="entry" href="${contents.docs()}#problems">${words.say("api.problems")}</a>
      <ul class="list sub terms">
        @for(var problem : contents.problems())
          <li><a class="entry" href="${contents.docs()}#${problem.name()}">${problem.name()}</a></li>
        @endfor
      </ul>
    </li>
  </ul>
</nav>
