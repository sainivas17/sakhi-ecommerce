package com.sareestore.auth.persistence;

import com.sareestore.auth.domain.AdminUser;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

public interface AdminUserRepository extends Repository<AdminUser, UUID> {

  AdminUser save(AdminUser entity);

  Optional<AdminUser> findById(UUID id);
}
