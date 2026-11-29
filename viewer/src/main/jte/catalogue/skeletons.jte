<%-- The shapes of the views of an act's page, and the status line of its wait. js/loading.js puts
     the shape of the view that is coming over the text while the next page loads: text lines with
     sidenote blocks (Differences, Whole text), table rows (Synopsis), plain lines (Read). CSS shows it
     only after a second, so a quick page never shows it. --%>
<p class="page-status visually-hidden" role="status" aria-live="polite"></p>
<template id="skeleton-read"><div class="skeleton-over" aria-hidden="true"><div class="skeleton" data-placed="over"><i class="line short"></i><i class="line"></i><i class="line short"></i><i class="line"></i><i class="line short"></i><i class="line"></i><i class="line short"></i><i class="line"></i></div></div></template>
<template id="skeleton-differences"><div class="skeleton-over" aria-hidden="true"><div class="skeleton" data-placed="over" data-shape="noted"><i class="line short"></i><b class="block"></b><i class="line"></i><i class="line short"></i><b class="block"></b><i class="line"></i><i class="line short"></i><b class="block"></b></div></div></template>
<template id="skeleton-whole"><div class="skeleton-over" aria-hidden="true"><div class="skeleton" data-placed="over" data-shape="noted"><i class="line short"></i><i class="line"></i><b class="block"></b><i class="line short"></i><i class="line"></i><i class="line short"></i><b class="block"></b><i class="line"></i></div></div></template>
<template id="skeleton-synopsis"><div class="skeleton-over" aria-hidden="true"><div class="skeleton" data-placed="over" data-shape="rows"><i class="line short"></i><i class="line"></i><i class="line short"></i><i class="line"></i><i class="line short"></i><i class="line"></i><i class="line short"></i><i class="line"></i></div></div></template>
