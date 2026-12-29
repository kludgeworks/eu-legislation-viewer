// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import static dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame.Assets.Script.Kind.DEFERRED;
import static dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame.Assets.Script.Kind.MODULE;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.web.servlet.resource.ResourceUrlProvider;
import org.springframework.web.servlet.resource.ResourceUrlProviderExposingInterceptor;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.WebUtils;
import tools.jackson.databind.json.JsonMapper;

/**
 * The frame of a page: what is around the content of every page:
 *
 * <ul>
 *   <li>the site bar
 *   <li>the notice
 *   <li>the theme switch
 *   <li>the link back to the results of a search
 * </ul>
 *
 * <p>A handler of a page takes the frame as an argument, which {@link FrameResolver} makes from the
 * request. The handler passes the frame to the view of its page, for the layout.
 *
 * @param theme the colour theme of the reader, from the {@link #THEME} cookie. It is {@link
 *     Theme#SYSTEM} if there is no cookie.
 * @param here the path and query of the page. The theme switch comes back to it.
 * @param assets the locations of the stylesheet and scripts of the page
 * @param results the last search of the reader, from the {@link #SEARCH} cookie. It is none if
 *     there is no cookie.
 * @param words the words of the viewer in the language of the reader: the language of the {@link
 *     #LANGUAGE} cookie, or else the first language of the browser that the frame has
 */
public record Frame(
    Theme theme, String here, Assets assets, @Nullable Results results, Words words) {
  /** The cookie that keeps the theme of the reader. */
  public static final String THEME = "theme";

  /**
   * The cookie that keeps the language that the reader chose for the frame. It holds the tag of the
   * language, for example {@code en-GB}. The legal text has its own language, in its address.
   */
  public static final String LANGUAGE = "language";

  /**
   * The cookie that keeps the last search of the reader for a while. It holds the query of the home
   * page. For example, {@code q=aviation+security&amp;type=regulation}. Thus the address of an act
   * does not need to carry the search.
   */
  public static final String SEARCH = "search";

  /** Returns the frame of the page that {@code request} asks for. */
  static Frame of(HttpServletRequest request) {
    var cookie = WebUtils.getCookie(request, THEME);
    var language = WebUtils.getCookie(request, LANGUAGE);
    var query = request.getQueryString();
    return new Frame(
        Theme.ofCode(cookie == null ? null : cookie.getValue()).orElse(Theme.SYSTEM),
        request.getRequestURI() + (query == null ? "" : "?" + query),
        Assets.of(request),
        Results.of(WebUtils.getCookie(request, SEARCH)),
        Words.of(
            language == null ? null : language.getValue(), Collections.list(request.getLocales())));
  }

  /**
   * The results of a search, as the site bar links back to them. For example, "‹ Results for
   * “aviation security”".
   *
   * @param words what the reader searched for, as they typed it
   * @param href the address of the results. It is built again from the words and the kind in the
   *     cookie. It is not taken from the cookie.
   */
  public record Results(String words, String href) {
    static @Nullable Results of(@Nullable Cookie cookie) {
      if (cookie == null) {
        return null;
      }
      var query =
          UriComponentsBuilder.fromUriString("/?" + cookie.getValue()).build().getQueryParams();
      var words = decoded(query.getFirst("q"));
      if (words == null || words.isBlank()) {
        return null;
      }
      var type = decoded(query.getFirst("type"));
      var href = UriComponentsBuilder.fromPath("/").queryParam("q", words);
      if (type != null) {
        href.queryParam("type", type);
      }
      return new Results(words, href.encode().build().toUriString());
    }

    private static @Nullable String decoded(@Nullable String value) {
      return value == null ? null : URLDecoder.decode(value, StandardCharsets.UTF_8);
    }
  }

  /**
   * The stylesheets and scripts of the page. The URL of each file contains a hash of its content.
   * For example, {@code /css/site-<hash>.css}. The property {@code
   * spring.web.resources.chain.strategy.content} enables this. Thus a page always asks for the
   * current files, never for an old copy that a browser kept.
   */
  public record Assets(
      List<String> css,
      String imports,
      List<Script> scripts,
      String htmxSse,
      String highlight,
      String highlightHttp,
      String examples,
      String actDetail,
      String actSteps,
      Icons icons) {
    /** The page scripts that another page script can import, by their paths without a hash. */
    private static final List<String> MODULES = List.of("/js/words.js");

    private static final JsonMapper JSON = JsonMapper.builder().build();

    static Assets of(HttpServletRequest request) {
      // Spring MVC sets this attribute on every request that its handlers serve.
      var urls =
          (ResourceUrlProvider)
              request.getAttribute(
                  ResourceUrlProviderExposingInterceptor.RESOURCE_URL_PROVIDER_ATTR);
      return new Assets(
          List.of(
              url(urls, request, "/css/site.css"),
              url(urls, request, "/css/legaltext.css"),
              url(urls, request, "/css/pages/act-page.css"),
              url(urls, request, "/css/pages/act.css"),
              url(urls, request, "/css/pages/history.css"),
              url(urls, request, "/css/pages/outlined.css"),
              url(urls, request, "/css/pages/amending.css"),
              url(urls, request, "/css/pages/home.css"),
              url(urls, request, "/css/pages/act-lookup.css"),
              url(urls, request, "/css/pages/handbook.css"),
              url(urls, request, "/css/pages/api-docs.css"),
              url(urls, request, "/css/components/site-notice.css"),
              url(urls, request, "/css/components/site-bar.css"),
              url(urls, request, "/css/components/theme-switch.css"),
              url(urls, request, "/css/components/button.css"),
              url(urls, request, "/css/components/skeleton.css"),
              url(urls, request, "/css/components/loading-part.css"),
              url(urls, request, "/css/components/compare-steps.css"),
              url(urls, request, "/css/components/act-status.css"),
              url(urls, request, "/css/components/amending-acts.css"),
              url(urls, request, "/css/components/amending-status.css"),
              url(urls, request, "/css/components/change-groups.css"),
              url(urls, request, "/css/components/change-sequence.css"),
              url(urls, request, "/css/components/corrigenda.css"),
              url(urls, request, "/css/components/days-between.css"),
              url(urls, request, "/css/components/act-head.css"),
              url(urls, request, "/css/components/day-control.css"),
              url(urls, request, "/css/components/journal-link.css"),
              url(urls, request, "/css/components/outline.css"),
              url(urls, request, "/css/components/reading-card.css"),
              url(urls, request, "/css/components/read-text.css"),
              url(urls, request, "/css/components/failure-panel.css"),
              url(urls, request, "/css/components/preparing.css"),
              url(urls, request, "/css/components/arriving.css"),
              url(urls, request, "/css/components/period.css"),
              url(urls, request, "/css/components/controls.css"),
              url(urls, request, "/css/components/differences.css"),
              url(urls, request, "/css/components/sidenote.css"),
              url(urls, request, "/css/components/ledger.css"),
              url(urls, request, "/css/components/annex-fold.css"),
              url(urls, request, "/css/components/find-act.css"),
              url(urls, request, "/css/components/looking.css"),
              url(urls, request, "/css/components/search-results.css"),
              url(urls, request, "/css/components/handbook-contents.css"),
              url(urls, request, "/css/components/api-example.css"),
              url(urls, request, "/css/components/act-sign.css"),
              url(urls, request, "/css/components/open-change.css"),
              url(urls, request, "/css/components/provision-history.css")),
          imports(urls, request),
          List.of(
              new Script(url(urls, request, "/webjars/htmx.org/dist/htmx.min.js"), DEFERRED),
              new Script(url(urls, request, "/webjars/htmx.org/dist/ext/hx-sse.min.js"), DEFERRED),
              new Script(url(urls, request, "/js/theme.js"), MODULE),
              new Script(url(urls, request, "/js/clock.js"), MODULE),
              new Script(url(urls, request, "/js/outline.js"), MODULE),
              new Script(url(urls, request, "/js/words.js"), MODULE),
              new Script(url(urls, request, "/js/tags.js"), MODULE),
              new Script(url(urls, request, "/js/divergence-notes.js"), MODULE),
              new Script(url(urls, request, "/js/sidenotes.js"), MODULE),
              new Script(url(urls, request, "/js/copy.js"), MODULE),
              new Script(url(urls, request, "/js/daypicker.js"), MODULE),
              new Script(url(urls, request, "/js/loading.js"), MODULE)),
          url(urls, request, "/webjars/htmx.org/dist/ext/hx-sse.min.js"),
          url(urls, request, "/webjars/highlightjs__cdn-assets/highlight.min.js"),
          url(urls, request, "/webjars/highlightjs__cdn-assets/languages/http.min.js"),
          url(urls, request, "/js/examples.js"),
          url(urls, request, "/js/act-detail.js"),
          url(urls, request, "/js/act-steps.js"),
          new Icons(
              url(urls, request, "/favicon.svg"),
              url(urls, request, "/favicon.ico"),
              url(urls, request, "/apple-touch-icon.png")));
    }

    public record Script(String src, Kind kind) {
      public enum Kind {
        DEFERRED,
        MODULE
      }
    }

    /**
     * The viewer's icon, as the browser's tab and the site bar show it: two bars, the lower one
     * shifted along, on a green tile.
     *
     * @param svg the icon, for browsers that take SVG, and the site bar
     * @param ico the icon for browsers that do not
     * @param touch the icon of a page saved to a phone's home screen, 180px square
     */
    public record Icons(String svg, String ico, String touch) {}

    /**
     * Returns the import map of the page, as JSON. A page script imports another one by its path
     * without a hash, for example {@code ./words.js}. The import map gives the browser the URL with
     * the hash for that path. Thus the browser loads each script one time, from the URL that the
     * page links.
     */
    private static String imports(@Nullable ResourceUrlProvider urls, HttpServletRequest request) {
      var imports = new LinkedHashMap<String, String>();
      MODULES.forEach(path -> imports.put(path, url(urls, request, path)));
      return JSON.writeValueAsString(Map.of("imports", imports));
    }

    /**
     * Returns {@code path} with the hash of its content. Returns {@code path} unchanged if Spring
     * MVC has no URL for it, or if there is no resource handling. A test, for example, has none.
     */
    private static String url(
        @Nullable ResourceUrlProvider urls, HttpServletRequest request, String path) {
      return urls == null
          ? path
          : Objects.requireNonNullElse(urls.getForRequestUrl(request, path), path);
    }
  }
}
