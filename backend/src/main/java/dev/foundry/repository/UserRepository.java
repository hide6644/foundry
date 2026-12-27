package dev.foundry.repository;

import dev.foundry.domain.User;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    Optional<User> findByIdAndDeletedAtIsNull(Long id);

    List<User> findAllByIdInAndDeletedAtIsNull(Collection<Long> ids);

    @Query("select u from User u where u.username = :username and u.deletedAt is null")
    Optional<User> findByUsername(@Param("username") String username);

    @Query("select u from User u where lower(u.username) = lower(:username) and u.deletedAt is null")
    Optional<User> findByUsernameIgnoreCase(@Param("username") String username);

    @Query("select u from User u where u.email = :email and u.deletedAt is null")
    Optional<User> findByEmail(@Param("email") String email);

    @Query("select count(u) > 0 from User u where lower(u.username) = lower(:username) and u.deletedAt is null")
    boolean existsByUsernameIgnoreCase(@Param("username") String username);

    @Query("select count(u) > 0 from User u where lower(u.email) = lower(:email) and u.deletedAt is null")
    boolean existsByEmailIgnoreCase(@Param("email") String email);

    @Query("select count(u) > 0 from User u where lower(u.email) = lower(:email) and u.id <> :id and u.deletedAt is null")
    boolean existsByEmailIgnoreCaseAndIdNot(@Param("email") String email, @Param("id") Long id);

    @Query("select u.password from User u where u.id = :id and u.deletedAt is null")
    Optional<String> findPasswordById(@Param("id") Long id);

    long countByDeletedAtIsNull();

    long countByEnabledTrueAndDeletedAtIsNull();

    long countByEnabledFalseAndDeletedAtIsNull();

    @Query("select count(u) from User u where u.deletedAt is null and (u.accountLocked = true or (u.lockedUntil is not null and u.lockedUntil > :now))")
    long countLockedUsers(@Param("now") Instant now);
}
