package com.swucjute.api.domain.worship.summary;

import java.util.*;

public final class ContentFilename {
  private ContentFilename() {}

  private static final Map<String, String> BOOKS =
      Map.ofEntries(
          Map.entry("창", "genesis"),
          Map.entry("출", "exodus"),
          Map.entry("시", "psalms"),
          Map.entry("잠", "proverbs"),
          Map.entry("사", "isaiah"),
          Map.entry("마", "matthew"),
          Map.entry("막", "mark"),
          Map.entry("눅", "luke"),
          Map.entry("요", "john"),
          Map.entry("행", "acts"),
          Map.entry("롬", "romans"),
          Map.entry("고전", "1corinthians"),
          Map.entry("고후", "2corinthians"),
          Map.entry("갈", "galatians"),
          Map.entry("엡", "ephesians"),
          Map.entry("빌", "philippians"),
          Map.entry("골", "colossians"),
          Map.entry("히", "hebrews"),
          Map.entry("약", "james"),
          Map.entry("계", "revelation"));

  public static String stem(SermonMetadata metadata) {
    var matcher =
        java.util.regex.Pattern.compile("^([가-힣]+)\\s*(\\d+)")
            .matcher(Objects.toString(metadata.verseReference(), ""));
    if (!matcher.find()) return "sermon";
    return BOOKS.getOrDefault(matcher.group(1), "scripture") + matcher.group(2);
  }
}
