package com.swucjute.api.domain.worship.summary;

import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class SummaryCardnewsController {
  private final SummaryCardnewsService service;
  private final CardnewsRenderer renderer;

  @GetMapping(
      value = "/api/v1/worships/{id}/summary/cardnews",
      produces = "text/html;charset=UTF-8")
  public ResponseEntity<String> published(
      @PathVariable Long id, @RequestParam(defaultValue = "deck") String variant) {
    return html(service.published(id), variant);
  }

  @PreAuthorize("@worshipAccess.canManage(authentication)")
  @GetMapping(
      value = "/api/v1/admin/worships/{id}/summary/versions/{versionId}/cardnews",
      produces = "text/html;charset=UTF-8")
  public ResponseEntity<String> version(
      @PathVariable Long id,
      @PathVariable String versionId,
      @RequestParam(defaultValue = "deck") String variant) {
    return html(service.version(id, versionId), variant);
  }

  @PreAuthorize("@worshipAccess.canManage(authentication)")
  @GetMapping("/api/v1/admin/worships/{id}/summary/versions/{versionId}/sermon.srt")
  public ResponseEntity<String> srt(@PathVariable Long id, @PathVariable String versionId) {
    var artifact = service.version(id, versionId);
    return ResponseEntity.ok()
        .header("Cache-Control", "no-store")
        .header(
            "Content-Disposition",
            "attachment; filename=sermon_" + artifact.filenameStem() + ".srt")
        .contentType(MediaType.parseMediaType("application/x-subrip;charset=UTF-8"))
        .body(artifact.extractedSrt());
  }

  private ResponseEntity<String> html(SummaryCardnews artifact, String variant) {
    return ResponseEntity.ok()
        .header("Content-Security-Policy", renderer.contentSecurityPolicy())
        .header("X-Content-Type-Options", "nosniff")
        .header("Cache-Control", "no-store")
        .contentType(MediaType.parseMediaType("text/html;charset=UTF-8"))
        .body(artifact.html(variant));
  }
}
