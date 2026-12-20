package com.ccmms.identity;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    Optional<AppUser> findByUsernameIgnoreCase(String username);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select appUser from AppUser appUser where appUser.id = :id")
    Optional<AppUser> findByIdForUpdate(@Param("id") UUID id);

    boolean existsByUsernameIgnoreCase(String username);

    List<AppUser> findAllByOrderByFullNameAsc();

    List<AppUser> findByRoleOrderByFullNameAsc(Role role);

    long countByRole(Role role);
}
