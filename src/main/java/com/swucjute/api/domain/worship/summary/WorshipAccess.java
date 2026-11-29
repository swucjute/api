package com.swucjute.api.domain.worship.summary;

import com.swucjute.api.domain.member.entity.*;
import com.swucjute.api.domain.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component("worshipAccess")
@RequiredArgsConstructor
public class WorshipAccess {
  private final MemberRepository members;
  private final Environment environment;

  public boolean canManage(Authentication authentication) {
    if (authentication == null || !authentication.isAuthenticated()) return false;
    if (environment.acceptsProfiles(Profiles.of("summary-local & !prod & !dev"))
        && authentication.getPrincipal()
            instanceof org.springframework.security.core.userdetails.User)
      return authentication.getAuthorities().stream()
          .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    try {
      return members
          .findById(Long.valueOf(authentication.getName()))
          .filter(
              m ->
                  m.getDeletedAt() == null
                      && m.getStatus() == MemberStatus.ACTIVE
                      && m.getMemberRole() == MemberRole.ADMIN)
          .isPresent();
    } catch (NumberFormatException e) {
      return false;
    }
  }
}
