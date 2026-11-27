@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.PreparingView.Progress
@param Progress progress
@param dev.groknull.kludgeworks.eu.legislation.viewer.site.Words words
<%-- Shows the progress of the act's preparation. PreparingView.Progress supplies the data. While
     nothing has started for the act, it shows that the act waits its turn. The queue is shared by
     all acts. After the start, it shows the three phases. The first converts each version and lists
     the versions that are being converted now, or that wait to be tried again after an attempt that
     failed. The second matches the provisions of each pair of consecutive versions, as soon as
     both are ready. The third is done at once: Cellar gives when each amended provision applies
     with the act.
     Under that, it shows the time the preparation has taken and how many versions are ready. The
     page's clock (<elapsed-time>) keeps the time current. While the act waits, a light aside shows beside
     the plain line. <rotating-aside> changes the aside every few seconds. The page morphs when the
     preparation changes (preparing.jte). The line #told tells screen readers how many versions are
     ready. --%>
<div id="progress" class="progress" aria-busy="true">
  @if(progress.waiting() != null)
    <div class="queue">
      <p class="calm"><strong>${words.say("progress.waiting.heading")}</strong> ${words.say(progress.waiting())}</p>
      <rotating-aside class="joke" aria-hidden="true" asides="${progress.asides(words)}">${words.say(Progress.ASIDES.getFirst())}</rotating-aside>
    </div>
  @else
    <ol class="phases">
      <li class="phase">
        <strong class="step">${words.say("progress.phase.convert")}</strong>
        @for(var line : progress.running())
          <p class="now">${words.say(line)}</p>
        @endfor
        <progress class="meter" value="${progress.settled()}" max="${progress.size()}">${words.say(progress.counts())}</progress>
      </li>
      <li class="phase">
        <strong class="step">${words.say("progress.phase.match")}</strong>
        <p class="now">${words.say("progress.phase.match.when")}</p>
      </li>
      <li class="phase complete">
        <strong class="step">${words.say("progress.phase.dates")}</strong>
        <p class="now">${words.say(progress.dates())}</p>
      </li>
    </ol>
  @endif
  <p class="time">${words.say("progress.elapsed")} <elapsed-time seconds="${progress.seconds()}"><time datetime="PT${progress.seconds()}S">${progress.elapsed()}</time></elapsed-time> · ${words.say(progress.counts())}</p>
</div>
