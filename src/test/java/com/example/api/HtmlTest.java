package com.example.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class HtmlTest {

  @Test
  void escapesTheCharactersThatWouldBreakOutOfElementContent() {
    assertThat(Html.esc("<script>alert(1)</script>"))
      .isEqualTo("&lt;script&gt;alert(1)&lt;/script&gt;");
  }

  @Test
  void escapesQuotesSoAValueCannotEscapeAnAttribute() {
    assertThat(Html.esc("\" onmouseover=\"steal()")).doesNotContain("\"");
    assertThat(Html.esc("' onfocus='x")).doesNotContain("'");
  }

  @Test
  void escapesAmpersandsFirstSoEntitiesAreNotDoubleDecoded() {
    assertThat(Html.esc("&lt;")).isEqualTo("&amp;lt;");
  }

  @Test
  void treatsAbsentTextAsEmptyRatherThanPrintingNull() {
    assertThat(Html.esc(null)).isEmpty();
  }

  @Test
  void escapesTheTitleItPutsIntoThePageShell() {
    var html = Html.page("<img src=x onerror=alert(1)>", "<p>body</p>", "");
    assertThat(html).doesNotContain("<img src=x");
    assertThat(html).contains("&lt;img src=x");
  }

  @Test
  void escapesLinkHrefAndText() {
    var link = Html.link("/framework/\"><script>", "<b>name</b>");
    assertThat(link).doesNotContain("<script");
    assertThat(link).doesNotContain("<b>");
  }

  @Test
  void addsAMetaRefreshOnlyWhenAsked() {
    assertThat(Html.page("t", "", "", 10)).contains("http-equiv=\"refresh\"");
    assertThat(Html.page("t", "", "")).doesNotContain("http-equiv=\"refresh\"");
  }
}
