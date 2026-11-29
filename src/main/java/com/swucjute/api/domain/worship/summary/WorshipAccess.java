package com.swucjute.api.domain.worship.summary;

import com.swucjute.api.global.security.authz.Authz;
import com.swucjute.api.global.security.authz.Permission;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component("worshipAccess")
@RequiredArgsConstructor
public class WorshipAccess {
  private final Authz authz;
  private final Environment environment;

  public boolean canManage(Authentication authentication) {
    if (authentication == null || !authentication.isAuthenticated()) return false;
    if (environment.acceptsProfiles(Profiles.of("summary-local & !prod & !dev"))
        && authentication.getPrincipal()
            instanceof org.springframework.security.core.userdetails.User)
      return authentication.getAuthorities().stream()
          .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    return authz.can(authentication, Permission.WORSHIP_MANAGE);
  }
}
