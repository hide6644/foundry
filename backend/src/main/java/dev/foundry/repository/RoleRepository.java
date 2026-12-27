package dev.foundry.repository;

import dev.foundry.domain.Role;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, String> {

    List<Role> findAllByOrderByNameAsc();

    Set<Role> findByNameIn(Collection<String> names);
}
