package com.ebr.simulation.auth.repository;

import com.ebr.simulation.auth.entity.Role;
import com.ebr.simulation.auth.entity.RoleName;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, RoleName> {
}
