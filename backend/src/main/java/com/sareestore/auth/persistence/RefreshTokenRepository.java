package com.sareestore.auth.persistence;

import com.sareestore.auth.domain.RefreshToken;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends Repository<RefreshToken, UUID> {

  RefreshToken save(RefreshToken entity);

  Optional<RefreshToken> findById(UUID id);

  Optional<RefreshToken> findByTokenHash(String tokenHash);

  /** Only the id, so the token itself can be read after its admin is locked. */
  @Query("select token.adminUser.id from RefreshToken token where token.tokenHash = :tokenHash")
  Optional<UUID> findAdminUserIdByTokenHash(@Param("tokenHash") String tokenHash);

  /** The one usable token of a family; empty once the family has been revoked. */
  Optional<RefreshToken> findByFamilyIdAndRevokedAtIsNull(UUID familyId);

  /**
   * Revokes the family's usable token. Runs at once rather than at flush, so a successor can be
   * inserted afterwards without breaking the one-live-token index.
   *
   * @return how many tokens were revoked: 0 when the family had already ended
   */
  @Modifying(flushAutomatically = true)
  @Query(
      """
      update RefreshToken token set token.revokedAt = :now, token.updatedAt = :now
      where token.familyId = :familyId and token.revokedAt is null
      """)
  int revokeFamily(@Param("familyId") UUID familyId, @Param("now") Instant now);
}
