package com.sareestore.auth.persistence;

import com.sareestore.auth.domain.RefreshToken;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

public interface RefreshTokenRepository extends Repository<RefreshToken, UUID> {

  RefreshToken save(RefreshToken entity);

  Optional<RefreshToken> findById(UUID id);
}
