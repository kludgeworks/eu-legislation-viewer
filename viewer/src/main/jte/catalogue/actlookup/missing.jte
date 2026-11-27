@param String eli
<%-- Says that no act has the address: the Publications Office has no act with the ELI. The act's
     page shows it when the lookup ends so, with 404 when it is loaded again. --%>
<section class="failure-panel" role="alert" aria-labelledby="no-act">
  <div class="top">
    <h2 id="no-act" class="what">No act has this address</h2>
    <p class="meaning">The Publications Office has no act with the ELI ${eli}.</p>
  </div>
  <div class="choices">
    <a class="button" href="/">Find an act</a>
  </div>
</section>
