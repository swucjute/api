package com.swucjute.api.domain.worship.summary;

import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class CardnewsRenderer {
  public record Pages(String deck, String bullet, String prose) {}

  private final String css = resource("style.css"), script = resource("navigation.js");

  public Pages render(WeeklyContent c, SermonMetadata m) {
    if (m.worshipDate() == null) throw new PipelineFailure("WORSHIP_DATE_REQUIRED", false);
    var cards = new ArrayList<String>();
    cards.add(cover(c, m, false, 6));
    cards.add(
        card(
            "함께 기도할 내용",
            date(m),
            "결단의 기도",
            list(c.prayers().stream().map(WeeklyContent.Prayer::text).toList(), "pray")
                + (c.prayerRefrain().isBlank()
                    ? ""
                    : "<p class='quote'>" + escape(c.prayerRefrain()) + "</p>"),
            "",
            2,
            6,
            "none",
            "prayer-card",
            false));
    for (int i = 0; i < 3; i++) {
      var k = c.keywords().get(i);
      boolean featured = i == c.resolvedFeaturedQuoteIndex();
      String quote =
          featured ? "<p class='quote featured-quote'>“" + escape(k.quote()) + "”</p>" : "";
      cards.add(
          card(
              k.keyword(),
              m.verseReference(),
              k.title(),
              list(k.points(), "lines") + quote,
              "",
              i + 3,
              6,
              k.icon(),
              "keyword-card keyword-card-" + (i + 1) + (featured ? " featured-card" : ""),
              false));
    }
    cards.add(
        card(
            "이번 주 적용",
            m.verseReference(),
            "이번 주, 우리의 응답",
            list(c.questions(), "lines") + "<p class='quote'>" + escape(c.closing()) + "</p>",
            "",
            6,
            6,
            "none",
            "application-card",
            false));
    return new Pages(
        document(String.join("", cards), m, 6),
        document(cover(c, m, false, 1), m, 1),
        document(cover(c, m, true, 1), m, 1));
  }

  private String cover(WeeklyContent c, SermonMetadata m, boolean prose, int total) {
    String top =
        c.seriesTitle().isBlank() ? "주뜨청년부 주일예배" : c.seriesTitle() + " · " + c.seriesPart() + "편";
    String info =
        "<p class='ref'>"
            + escape(
                m.worshipDate().format(DateTimeFormatter.ofPattern("yyyy. M. d"))
                    + " · "
                    + m.verseReference()
                    + " · "
                    + m.preacherName())
            + "</p>";
    String body =
        info
            + (prose
                ? "<p class='prose'>" + escape(c.proseSummary()) + "</p>"
                : list(c.summaryLines(), "summary"));
    return card(top, date(m), m.sermonTitle(), body, "주뜨청년부", 1, total, c.coverIcon(), "", true);
  }

  private String card(
      String top,
      String side,
      String title,
      String body,
      String footer,
      int n,
      int total,
      String icon,
      String layoutClass,
      boolean cover) {
    String classes =
        "card"
            + (cover ? " cover" : "")
            + (layoutClass.isBlank() ? "" : " " + layoutClass)
            + ("none".equals(icon) ? "" : " has-art");
    return "<section class='"
        + classes
        + "' aria-label='"
        + n
        + " / "
        + total
        + "'>"
        + "<div class='blob' style='width:190px;height:105px;right:-55px;bottom:25px;opacity:.4'></div>"
        + "<i class='dia' style='top:76px;right:23px'></i><i class='dia f' style='top:210px;left:12px'></i><i class='dia' style='bottom:85px;left:15px'></i>"
        + "<div class='top'><span>"
        + escape(top)
        + "</span><span>"
        + escape(side)
        + "</span></div>"
        + "<div class='content'><"
        + (cover ? "h1" : "h2")
        + ">"
        + escape(title)
        + "</"
        + (cover ? "h1" : "h2")
        + ">"
        + body
        + "</div>"
        + art(icon)
        + "<div class='foot"
        + (footer.isBlank() ? " page-only" : "")
        + "'>"
        + (footer.isBlank() ? "" : "<span>" + escape(footer) + "</span>")
        + "<span>"
        + n
        + " / "
        + total
        + "</span></div></section>";
  }

  private String document(String cards, SermonMetadata m, int count) {
    var nav = new StringBuilder();
    for (int i = 0; i < count; i++)
      nav.append("<button type='button' aria-label='")
          .append(i + 1)
          .append("번 카드' ")
          .append(i == 0 ? "class='on' aria-current='true'" : "aria-current='false'")
          .append("></button>");
    return "<!doctype html><html lang='ko'><head><meta charset='UTF-8'><meta name='viewport' content='width=device-width,initial-scale=1'><title>"
        + escape(m.sermonTitle())
        + "</title><link href='https://fonts.googleapis.com/css2?family=Nanum+Pen+Script&amp;family=Noto+Sans+KR:wght@400;500;700&amp;display=swap' rel='stylesheet'><style>"
        + css
        + "</style></head><body><main class='deck' id='deck'>"
        + cards
        + "</main><nav class='nav' aria-label='카드 선택'>"
        + nav
        + "</nav>"
        + (count > 1 ? "<p class='hint'>옆으로 넘기거나 ← → 키를 사용하세요</p>" : "")
        + "<script>"
        + script
        + "</script></body></html>";
  }

  public String contentSecurityPolicy() {
    try {
      String hash =
          Base64.getEncoder()
              .encodeToString(
                  java.security.MessageDigest.getInstance("SHA-256")
                      .digest(script.getBytes(StandardCharsets.UTF_8)));
      return "sandbox allow-scripts; default-src 'none'; style-src 'unsafe-inline' https://fonts.googleapis.com; font-src https://fonts.gstatic.com; script-src 'sha256-"
          + hash
          + "'; base-uri 'none'; form-action 'none'";
    } catch (java.security.NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  private static String list(List<String> text, String type) {
    return "<ul class='"
        + type
        + "'>"
        + String.join("", text.stream().map(s -> "<li>" + escape(s) + "</li>").toList())
        + "</ul>";
  }

  public static String escape(String s) {
    return s == null
        ? ""
        : s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;");
  }

  private static String date(SermonMetadata m) {
    return m.worshipDate().format(DateTimeFormatter.ofPattern("yy.MM.dd."));
  }

  private static String resource(String name) {
    try (var in = new ClassPathResource("cardnews/" + name).getInputStream()) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    } catch (java.io.IOException e) {
      throw new IllegalStateException("Card template missing", e);
    }
  }

  private static String art(String icon) {
    String path =
        switch (icon) {
          case "wheat" ->
              "<path d='M35 70V20M55 70V12M35 28Q10 8 18 33Q26 40 35 38M35 40Q60 18 49 44L35 50M55 23Q35 1 40 24L55 35M55 40Q82 15 73 42L55 53'/>";
          case "sheep" ->
              "<path d='M15 52C0 45 5 30 15 30C10 10 32 8 38 20C50 5 69 15 64 27C85 26 89 47 70 52ZM22 52V70M38 52V70M59 52V70M70 52V70'/><circle cx='74' cy='35' r='1'/>";
          case "wood" ->
              "<path d='M10 62L72 22M20 68L80 29M8 21L72 66M16 15L81 60M10 62L20 68M72 22L80 29M8 21L16 15M72 66L81 60'/>";
          case "donkey" ->
              "<path d='M15 45L62 45L66 20L78 25L85 34L74 38L72 58L19 58ZM25 58V75M56 58V75M66 20L65 4L71 18M73 23L77 7L78 25M15 45L7 55'/>";
          case "seed" ->
              "<path d='M8 64H85M16 74H78M48 64V32M48 49Q24 25 20 38Q25 50 48 49M48 39Q70 15 75 31Q69 42 48 39'/><ellipse cx='18' cy='17' rx='4' ry='7'/>";
          case "lamp" ->
              "<path d='M25 62Q10 54 19 42H65Q65 62 45 62ZM27 62L24 70H62L57 62M62 44L85 34L73 48M21 45Q0 25 8 52L18 54M80 29Q66 12 80 6Q92 21 80 29'/>";
          default -> "";
        };
    return path.isEmpty()
        ? ""
        : "<svg class='art' aria-hidden='true' viewBox='0 0 95 80'>" + path + "</svg>";
  }
}
