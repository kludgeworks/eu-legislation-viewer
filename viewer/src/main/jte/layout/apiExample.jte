@import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExample
@param ApiExample example
<%-- Shows an example of the API as a card: the request, then the body of the answer, its headers and
     the request as a curl command, each in a block that js/examples.js makes a tab of. The example
     is data (ApiExample), which a documenting test recorded. --%>
<figure class="api-example">
<figcaption><span class="api-method">${example.method()}</span> <span class="api-path">${example.path()}</span> <span class="api-status" data-status="${example.status()}">${example.status()} ${example.reason()}</span></figcaption>
@if(example.body() != null)<pre data-tab="Response"><code class="language-json">${example.body()}</code></pre>@endif
<pre data-tab="Headers"><code class="language-http">HTTP/1.1 ${example.status()} ${example.reason()}${"\n"}@for(var header : example.headers())${header.name()}: ${header.value()}${"\n"}@endfor</code></pre>
<pre data-tab="curl"><code class="language-bash">${example.curl()}</code></pre>
</figure>
