@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.DayView
@param DayView day
@param dev.groknull.kludgeworks.eu.legislation.viewer.site.Words words
@param String id = "on"
<%-- Shows the day control of a page: one field that sets the day of the page, or its two days.
     DayView supplies the data. Without scripts it is a GET form with one date box, or with two
     date boxes where the page has two days. The element <day-picker> (daypicker.js) hides the
     boxes and shows one field with a calendar. The calendar opens on one day. Where the page has
     an address for two days (data-range), a switch in the calendar lets the reader select two
     days. The calendar puts a dot on each day with a change (data-changes) and names the acts of
     the day. A hidden box keeps the provision that a page with two days is limited to.
     The element makes its field and its calendar itself, so a morph of the page must not change
     them. Its id has its days, and the page keeps it (hx-preserve): with the same days it stays as
     it is, and with other days the page brings a new one. --%>
<day-picker class="day-control" id="${id}-picker-${day.from() == null ? "" : day.from() + "-"}${day.on()}" hx-preserve data-single="${day.single()}" data-range="${day.range()}" data-changes="${day.changes(words)}">
  <form class="on" method="get" action="${day.from() == null ? day.single() : day.range()}">
    @if(day.from() == null)
      <label for="${id}">${words.say("day.label")}</label>
      <input id="${id}" name="on" class="box" type="date" value="${day.on()}" required>
    @else
      <label for="${id}-from">${words.say("day.label")}</label>
      <input id="${id}-from" name="from" class="box" type="date" value="${day.from()}" required>
      <label class="second" for="${id}">${words.say("day.label.second")}</label>
      <input id="${id}" name="to" class="box" type="date" value="${day.on()}" required>
    @endif
    @if(day.occurrence() != null)<input type="hidden" name="occurrence" value="${day.occurrence()}">@endif
    <button class="go">${words.say("day.go")}</button>
  </form>
</day-picker>
