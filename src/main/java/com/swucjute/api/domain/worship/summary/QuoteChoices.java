package com.swucjute.api.domain.worship.summary;

import java.util.*;
import java.util.regex.Pattern;

/** Complete short sentences sliced from the source, with IDs retained for audit. */
public final class QuoteChoices {
  private QuoteChoices() {}

  public record Choice(String key, String text, List<Integer> sourceIds) {}

  public static List<Choice> from(SummaryTranscript doc) {
    var cues = doc.scope().sermon(doc.transcript());
    var text = new StringBuilder();
    var starts = new ArrayList<Integer>();
    var ends = new ArrayList<Integer>();
    for (var cue : cues) {
      starts.add(text.length());
      text.append(cue.text().replaceAll("\\s+", " "));
      ends.add(text.length());
      text.append(' ');
    }
    var matcher = Pattern.compile("[^.!?]+[.!?]+").matcher(text);
    var result = new ArrayList<Choice>();
    while (matcher.find()) {
      String sentence = matcher.group().strip();
      if (sentence.length() < 8
          || sentence.length() > 80
          || sentence.contains("[")
          || sentence.contains("]")) continue;
      int start = matcher.start();
      while (start < matcher.end() && Character.isWhitespace(text.charAt(start))) start++;
      var ids = new ArrayList<Integer>();
      for (int i = 0; i < cues.size(); i++)
        if (ends.get(i) > start && starts.get(i) < matcher.end()) ids.add(cues.get(i).id());
      if (ids.size() > 6) continue;
      result.add(new Choice("Q" + (result.size() + 1), sentence, List.copyOf(ids)));
    }
    return List.copyOf(result);
  }
}
