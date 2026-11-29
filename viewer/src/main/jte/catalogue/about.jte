@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.AboutPage
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
@param Frame frame
@param AboutPage about
<%-- Shows the About page (AboutPage): what the viewer is, what it keeps about a reader (Privacy),
     and the build, in the frame that it shares with the documentation of the API (handbook.jte).
     The footer of the home page links to Privacy by its id. The names of the two cookies are data. --%>
!{var words = frame.words();}
@template.catalogue.handbook(frame = frame, title = words.text("about.title"), contents = about.contents(), content = @`
  <h1 class="title">${words.say("about.heading")}</h1>
  <section id="what">
    <h2 class="part">${words.say("about.what.heading")}</h2>
    <p>${words.say("about.what.reader")}</p>
    <p>${words.say(about.authentic())}</p>
    <p>${words.say(about.source())}</p>
  </section>
  <section id="privacy">
    <h2 class="part">${words.say("about.privacy.heading")}</h2>
    <p>${words.say("about.privacy.cookies")}</p>
    <dl class="named">
      <dt class="name">theme</dt>
      <dd class="meaning">${words.say("about.privacy.theme")}</dd>
      <dt class="name">search</dt>
      <dd class="meaning">${words.say("about.privacy.search")}</dd>
    </dl>
    <p>${words.say("about.privacy.shared")}</p>
    <p>${words.say("about.privacy.record")}</p>
  </section>
  <section id="build">
    <h2 class="part">${words.say("about.build.heading")}</h2>
    <dl class="named">
      <dt>${words.say("about.build.release")}</dt>
      <dd class="meaning mono">${about.release()}</dd>
    </dl>
  </section>
`)
