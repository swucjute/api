package com.swucjute.api.domain.worship.summary;

import com.swucjute.api.global.exception.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class YoutubeVideoId {
  private YoutubeVideoId() {}

  public static String parse(String url) {
    if (url == null || url.isBlank()) return null;
    try {
      URI u = URI.create(url);
      String host = u.getHost();
      String id = null;
      if (!"https".equalsIgnoreCase(u.getScheme())
          || u.getRawUserInfo() != null
          || u.getPort() != -1
          || host == null) throw new IllegalArgumentException();
      host = host.toLowerCase(Locale.ROOT);
      if (host.equals("youtu.be")) id = u.getPath().substring(1);
      else if (Set.of("youtube.com", "www.youtube.com", "m.youtube.com").contains(host)) {
        String[] parts = u.getPath().split("/");
        if (parts.length == 3 && Set.of("live", "shorts", "embed").contains(parts[1]))
          id = parts[2];
        else if (u.getPath().equals("/watch") && u.getRawQuery() != null)
          for (String pair : u.getRawQuery().split("&"))
            if (pair.startsWith("v="))
              id = URLDecoder.decode(pair.substring(2), StandardCharsets.UTF_8);
      }
      if (id == null || !id.matches("[A-Za-z0-9_-]{11}")) throw new IllegalArgumentException();
      return id;
    } catch (IllegalArgumentException | IndexOutOfBoundsException e) {
      throw new CustomException(ErrorCode.INVALID_INPUT);
    }
  }
}
