package com.expensemanager.repository;

import com.expensemanager.entity.AppInstall;
import com.expensemanager.entity.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AppInstallRepository extends JpaRepository<AppInstall, Long> {

    Optional<AppInstall> findByDeviceInstallId(String deviceInstallId);

    long countByPlatform(AppUser.Platform platform);
}
