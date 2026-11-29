package com.swucjute.api.domain.worship.summary;

import com.fasterxml.jackson.databind.*;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import org.springframework.stereotype.Component;

@Component
public class ProviderHttp {
  private final HttpClient client =
      HttpClient.newBuilder()
          .connectTimeout(Duration.ofSeconds(10))
          .followRedirects(HttpClient.Redirect.NEVER)
          .build();
  private final ObjectMapper mapper;

  public ProviderHttp(ObjectMapper mapper) {
    this.mapper = mapper;
  }

  public String send(HttpRequest request, int maxBytes, String provider) {
    try {
      var response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
      int status = response.statusCode();
      if (status < 200 || status >= 300) {
        String code = provider + "_HTTP_" + status;
        throw new PipelineFailure(code, status == 429 || status >= 500);
      }
      if (response.body().length > maxBytes)
        throw new PipelineFailure(provider + "_RESPONSE_TOO_LARGE", false);
      return new String(response.body(), java.nio.charset.StandardCharsets.UTF_8);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new PipelineFailure(provider + "_INTERRUPTED", true);
    } catch (IOException e) {
      throw new PipelineFailure(provider + "_NETWORK_ERROR", true);
    }
  }

  public JsonNode json(HttpRequest request, String provider) {
    try {
      return mapper.readTree(send(request, 2000000, provider));
    } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
      throw new PipelineFailure(provider + "_INVALID_JSON", false);
    }
  }

  public JsonNode parse(String value) {
    try {
      return mapper.readTree(value);
    } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
      throw new PipelineFailure("INVALID_STORED_JSON", false);
    }
  }

  public String encode(Object value) {
    try {
      return mapper.writeValueAsString(value);
    } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
      throw new PipelineFailure("JSON_ENCODING_FAILED", false);
    }
  }

  public static HttpRequest.Builder request(String url) {
    return HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(90));
  }
}
