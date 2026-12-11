@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HandbookContents
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ApiResourceView
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ApiTermView
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
@param Frame frame
@param HandbookContents contents
@param java.util.List<ApiResourceView> resources
@param java.util.List<ApiTermView> problems
@param dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples examples
<%-- Shows the documentation of the API for people, on one page: how the API answers, each resource
     with its members and links, and each problem type, in the frame it shares with the About page
     (handbook.jte). Each module gives its resources and problem types as templates (ApiDocs).
     The av CURIE of a HAL document links to a relation by its name, /api/docs#act, and the type of
     a problem to its problem type, /api/docs#text-failed.

     The headings are words of the bundle. The description of the API is in English, in the templates.

     An example is a card (figure .api-example): the request, then the response's body, its headers
     and the request as curl. js/examples.js turns them into tabs, folds the repetitive members of a
     body, and colours them; without it, the card shows all three. --%>
!{var words = frame.words();}
@template.catalogue.handbook(frame = frame, title = words.text("api.title"), contents = contents, content = @`
  <script src="${frame.assets().highlight()}" defer></script>
  <script src="${frame.assets().highlightHttp()}" defer></script>
  <script type="module" src="${frame.assets().examples()}"></script>
  <div class="api-docs">
    <h1 class="title">${words.say("api.heading")}</h1>
    <p class="lead">The API gives the text of an EU act on a day that you choose, its versions, and the changes between two
      days, provision by provision. It is free and needs no key. It starts at
      <a href="/api"><span class="mono">/api</span></a>.</p>

    <section id="conventions">
      <h2 class="part">${words.say("api.conventions")}</h2>
      <dl class="rules">
        <dt class="term">Links</dt>
        <dd class="rule">Start at <a href="/api"><span class="mono">/api</span></a>. Each answer has links, in
          <span class="mono">_links</span>. To make the next request, follow a link. Do not make addresses yourself,
          because an address can change. The name of a link does not change. A link with
          <span class="mono">"templated" : true</span> is a template. Replace each <span class="mono">{name}</span>
          in it with a value.</dd>
        <dt class="term">Format</dt>
        <dd class="rule">The answers are HAL, <span class="mono">application/hal+json</span>. A link name from the
          <a href="https://www.iana.org/assignments/link-relations/link-relations.xhtml" rel="external">IANA registry<span aria-hidden="true"> ↗</span><span class="visually-hidden"> (opens the IANA registry)</span></a>
          has its usual meaning, for example <span class="mono">self</span> or <span class="mono">up</span>. A link
          name that starts with <span class="mono">av:</span> is a name of this API. Its link in
          <span class="mono">curies</span> leads to its description on this page.</dd>
        <dt class="term" id="versions">Versions</dt>
        <dd class="rule">
          <p>The API has a version number. This is version 1. To ask for a version, give it in the media type:
            <span class="mono">Accept: application/hal+json;version=1</span>. A request without a version gets
            version 1. A request for a version that the API does not have gets
            <span class="mono">400 Bad Request</span>.</p>
          <p>A version can get new members and new links. So ignore the members and links that you do not know. A
            change that can break a client makes a new version. The API then also keeps the earlier version until a
            date that it announces in the header <span class="mono">Sunset</span> of its answers.</p>
        </dd>
        <dt class="term">Schemas</dt>
        <dd class="rule">An answer for a <a href="#text">text</a>, a <a href="#occurrence">occurrence</a> or a
          <a href="#difference">difference</a> links to its JSON Schema, <span class="mono">describedby</span>. The
          schemas of version 1 are in <span class="mono">/api/schemas/v1/</span>. A schema lets an answer have
          members that it does not name.</dd>
        <dt class="term" id="waiting">Waiting</dt>
        <dd class="rule">
          <p>The viewer makes a text the first time that someone asks for it. Until the text is ready, the answer is
            <span class="mono">202 Accepted</span>. The answer has <span class="mono">Retry-After</span>, in
            seconds, and a link to the <a href="#preparation">preparation</a>.</p>
          <p>The viewer also reads an act from the Publications Office the first time that someone asks for it.
            Until it has the act, the answer is <span class="mono">202 Accepted</span>. The answer has
            <span class="mono">Retry-After</span>, in seconds, and <span class="mono">Location</span>: the address
            to ask again. If no act has the identifier, the answer is <span class="mono">404 Not Found</span>.</p>
          <p>To wait without asking again, follow the link <a class="mono" href="#events">av:events</a> of the
            preparation. It is a stream of events. The last event is <span class="mono">settled</span>:</p>
@template.site.apiExample(example = examples.of("act/events"))
        </dd>
        <dt class="term">Errors</dt>
        <dd class="rule">An error is a problem, <span class="mono">application/problem+json</span>. Its status tells the type
          of error. If the status is not enough, the problem also has a <span class="mono">type</span>. The types are
          in <a href="#problems">Problem types</a>.</dd>
        <dt class="term">Caching</dt>
        <dd class="rule">Each answer has an <span class="mono">ETag</span>. Send it again in
          <span class="mono">If-None-Match</span>. If the answer did not change, the status is
          <span class="mono">304 Not Modified</span>.</dd>
        <dt class="term">Changes</dt>
        <dd class="rule">The API is in development. Until its first release, version 1 can change without notice.</dd>
      </dl>
    </section>

    <section id="resources">
      <h2 class="part">${words.say("api.resources")}</h2>
      <p>The examples are answers that the API gave, for the act 2015/1998.</p>
      @for(var resource : resources)
        <section id="${resource.id()}">
          <h3 class="resource">${resource.title()}</h3>
          ${resource.html()}
        </section>
      @endfor
    </section>

    <section id="problems">
      <h2 class="part">${words.say("api.problems")}</h2>
      @for(var problem : problems)
        <section id="${problem.name()}">
          <h3 class="resource mono">${problem.name()}</h3>
          ${problem.description()}
        </section>
      @endfor
    </section>
  </div>
`)
