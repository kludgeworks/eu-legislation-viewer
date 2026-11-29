@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
@param Words words
@param Message line
<%-- What a page says while the viewer looks an act up at the Publications Office: the home page,
     and an act's page that waits for the act. A dot pulses before the line. After 15 s, a second
     line says that the Publications Office is slow. --%>
<div class="looking">
  <p class="line">${words.say(line)}</p>
  <p class="slow">${words.say("lookup.slow")}</p>
</div>
