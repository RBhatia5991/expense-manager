package com.expensemanager.repository;

import com.expensemanager.entity.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByAuthProviderAndProviderSubject(AppUser.AuthProvider authProvider, String providerSubject);

    Optional<AppUser> findByEmailIgnoreCase(String email);

    Optional<AppUser> findByPhoneNumber(String phoneNumber);

    long countByPlatform(AppUser.Platform platform);

    long countByAuthProvider(AppUser.AuthProvider authProvider);

    long countByRole(AppUser.Role role);

    List<AppUser> findTop100ByOrderByCreatedAtDesc();
}
