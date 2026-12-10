@import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
@param ApiExamples examples
<%-- The resource "Preparation" in the documentation of the API: its members, its links and its examples. --%>
<p>The preparation of the texts of an act in one language. The viewer converts the text of each version in that
  language, from the Formex of the Publications Office. See <a href="#waiting">Waiting</a>.</p>
<h4 class="aspect">Members</h4>
<dl class="api-members">
  <dt class="name">language</dt>
  <dd class="meaning">The language, by the EU's code. For example, <span class="mono">eng</span>.</dd>
  <dt class="name">started</dt>
  <dd class="meaning">When someone first asked for the act in the language.</dd>
  <dt class="name">settledAt</dt>
  <dd class="meaning">When its last text was made or failed. Null while the viewer prepares it.</dd>
  <dt class="name">ready</dt>
  <dd class="meaning">How many texts are ready.</dd>
  <dt class="name">failed</dt>
  <dd class="meaning">How many texts failed.</dd>
  <dt class="name">converting</dt>
  <dd class="meaning">How many texts the viewer makes now.</dd>
  <dt class="name">ahead</dt>
  <dd class="meaning">About how many texts of all acts are before its texts in the queue, while the viewer makes none of its
    texts.</dd>
</dl>
<p>The state of each text is in <span class="mono">_embedded.item</span>. A text that is ready links to it,
  <a class="mono" href="#text">av:text</a>. Each has:</p>
<dl class="api-members">
  <dt class="name">version</dt>
  <dd class="meaning">Where the version is in the versions: <span class="mono">oj</span>, or its date.</dd>
  <dt class="name">celex</dt>
  <dd class="meaning">The CELEX number of the document that holds the text.</dd>
  <dt class="name">progress</dt>
  <dd class="meaning"><span class="mono">waiting</span>, <span class="mono">converting</span>, <span class="mono">ready</span> or
    <span class="mono">failed</span>.</dd>
  <dt class="name">attempt</dt>
  <dd class="meaning">The number of the try that runs, or of the last try that failed while the text waits. 0 before the first try and
    when the text is ready or failed.</dd>
  <dt class="name">failure</dt>
  <dd class="meaning">Why the text failed, as in the problem <a class="mono" href="#text-failed">text-failed</a>. Null unless it
    failed.</dd>
  <dt class="name">retryable</dt>
  <dd class="meaning"><span class="mono">true</span> if to try again may help. Null unless it failed.</dd>
</dl>
<h4 class="aspect">Links</h4>
<dl class="api-members">
  <dt class="name">up</dt>
  <dd class="meaning">The act.</dd>
  <dt class="name" id="events">av:events</dt>
  <dd class="meaning">
    <p>The changes of the preparation, as a stream of server-sent events (<span class="mono">text/event-stream</span>).
      Use it to wait for a text without asking again.</p>
    <dl class="api-members">
      <dt class="name">preparation</dt>
      <dd class="meaning">The preparation changed. The data is its state, as JSON.</dd>
      <dt class="name">settled</dt>
      <dd class="meaning">Each text is ready or failed. The data is the state at the end. Then the stream ends.</dd>
    </dl>
    <p>The data has no links. To follow a link, ask for the preparation.</p>
  </dd>
  <dt class="name" id="retry">av:retry</dt>
  <dd class="meaning">Tries again to make the texts that failed, if to try again may help. Send <span class="mono">POST</span>, with no
    body. The answer is <span class="mono">202 Accepted</span>, with the preparation. The link is there only while
    there is such a text.</dd>
</dl>
