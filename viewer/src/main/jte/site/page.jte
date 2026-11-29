@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
@param Frame frame
@param String title
@param gg.jte.Content content
@param gg.jte.Content head = null
@param boolean search = true
<%-- Lays out every page: its head, the notice, the site bar, then its content. A boosted swap takes
     only the page's content. Thus what a page adds to its head (head) stays out of the swap.
     The site bar has a link back to the reader's last search results and a small Find an act box.
     The home page has its own box, so it leaves out both (search false).
     The head lists the words that the scripts say, in the language of the reader (js/words.js).
     The import map gives each script that another script imports its URL with the hash. --%>
<!DOCTYPE html>
<html lang="${frame.words().language()}" data-theme="${frame.theme().code()}">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <meta name="color-scheme" content="light dark">
  <title>${title}</title>
  @for(var word : frame.words().scripts().entrySet())
    <meta name="words:${word.getKey()}" content="${word.getValue()}">
  @endfor
  <link rel="icon" href="${frame.assets().icons().svg()}" type="image/svg+xml">
  <link rel="icon" href="${frame.assets().icons().ico()}" sizes="32x32">
  <link rel="apple-touch-icon" href="${frame.assets().icons().touch()}">
  @for(var href : frame.assets().css())
    <link rel="stylesheet" href="${href}">
  @endfor
  <script type="importmap">$unsafe{frame.assets().imports()}</script>
  <script src="${frame.assets().htmx()}" defer></script>
  <script src="${frame.assets().sse()}" defer></script>
  <script type="module" src="${frame.assets().theme()}"></script>
  <script type="module" src="${frame.assets().clock()}"></script>
  <script type="module" src="${frame.assets().outline()}"></script>
  <script type="module" src="${frame.assets().words()}"></script>
  <script type="module" src="${frame.assets().tags()}"></script>
  <script type="module" src="${frame.assets().divergenceNotes()}"></script>
  <script type="module" src="${frame.assets().sidenotes()}"></script>
  <script type="module" src="${frame.assets().copy()}"></script>
  <script type="module" src="${frame.assets().daypicker()}"></script>
  <script type="module" src="${frame.assets().loading()}"></script>
  ${head}
</head>
<body>
  <aside class="site-notice" aria-label="${frame.words().text("site.notice.label")}" role="note">
    <b class="status">${frame.words().say("site.notice.status")}</b>
    <span>${frame.words().say("site.notice.words")}</span>
  </aside>
  <nav class="site-bar" aria-label="${frame.words().text("site.label")}">
    <a class="name" href="/"><img src="${frame.assets().icons().svg()}" width="20" height="20" alt="">${frame.words().say("site.name")}</a>
    @if(search && frame.results() != null)
      <a class="results" href="${frame.results().href()}">${frame.words().say(Message.of("site.results").with("words", frame.results().words()))}</a>
    @endif
    @if(search)
      <form class="find" method="get" action="/" role="search">
        <label class="label" for="find">${frame.words().say("site.find.label")}</label>
        <input id="find" class="box" name="q" type="search" placeholder="${frame.words().text("site.find.hint")}">
      </form>
    @endif
    @template.site.theme(frame = frame)
  </nav>
  <main>${content}</main>
</body>
</html>
