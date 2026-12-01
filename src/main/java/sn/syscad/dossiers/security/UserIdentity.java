package sn.syscad.dossiers.security;

import java.util.Set;

public record UserIdentity(String userId, Set<UserRole> roles) {
  public UserIdentity {
    roles = Set.copyOf(roles);
  }

  public UserIdentity(String userId, UserRole role) {
    this(userId, Set.of(role));
  }

  public UserRole role() {
    return roles.stream().min(java.util.Comparator.comparingInt(UserRole::ordinal)).orElseThrow();
  }
}
