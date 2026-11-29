package com.swucjute.api.domain.role.repository;

import com.swucjute.api.domain.role.entity.Role;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, Long> {

  Optional<Role> findByCode(String code);

  boolean existsByCode(String code);

  List<Role> findAllByOrderByIdAsc();
}
