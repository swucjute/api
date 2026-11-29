package com.swucjute.api.domain.role.entity;

import com.swucjute.api.global.common.BaseEntity;
import com.swucjute.api.global.security.authz.Permission;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 역할. 권한 묶음이며 회원에게 RoleAssignment로 부여된다. */
@Getter
@Entity
@Table(
    name = "roles",
    uniqueConstraints = @UniqueConstraint(name = "uk_roles_code", columnNames = "code"))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Role extends BaseEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  /** 역할 코드 (예: SUPER_ADMIN). 생성 후 바꾸지 않는다. */
  @Column(nullable = false, length = 50)
  private String code;

  @Column(nullable = false, length = 100)
  private String name;

  @Column(length = 500)
  private String description;

  /** 보호 역할: API로 권한 변경·삭제 불가, 최고관리자만 부여·회수. */
  @Column(name = "is_protected", nullable = false)
  private boolean protectedRole;

  /** 기본 제공 역할: 삭제 불가. */
  @Column(name = "is_built_in", nullable = false)
  private boolean builtIn;

  @ElementCollection(fetch = FetchType.EAGER)
  @CollectionTable(
      name = "role_permissions",
      joinColumns = @JoinColumn(name = "role_id"),
      foreignKey = @ForeignKey(name = "fk_role_permissions_role"))
  @Enumerated(EnumType.STRING)
  // ENUM 대신 VARCHAR: 권한 코드를 추가할 때 DB 마이그레이션 없이 저장할 수 있게
  @Column(name = "permission", nullable = false, length = 50, columnDefinition = "varchar(50)")
  private Set<Permission> permissions = new HashSet<>();

  public static Role builtIn(BuiltInRole builtIn) {
    Role role = new Role();
    role.code = builtIn.name();
    role.name = builtIn.getLabel();
    role.protectedRole = builtIn.isProtectedRole();
    role.builtIn = true;
    role.permissions = new HashSet<>(builtIn.getDefaultPermissions());
    return role;
  }

  public static Role custom(
      String code, String name, String description, Set<Permission> permissions) {
    Role role = new Role();
    role.code = code;
    role.name = name;
    role.description = description;
    role.permissions = new HashSet<>(permissions);
    return role;
  }

  public void changePermissions(Set<Permission> permissions) {
    this.permissions.clear();
    this.permissions.addAll(permissions);
  }

  public Set<Permission> permissionSet() {
    return permissions.isEmpty() ? EnumSet.noneOf(Permission.class) : EnumSet.copyOf(permissions);
  }
}
