package com.sareestore.auth.domain;

import com.sareestore.audit.domain.AuditService;
import com.sareestore.auth.persistence.AdminUserRepository;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** Creates the first admin from configuration when there is none (SPEC §11). */
@Service
public class BootstrapAdminService {

  static final String AUDIT_ACTION = "ADMIN_USER_CREATED";
  static final String AUDIT_ENTITY_TYPE = "ADMIN_USER";

  private static final String FIRST_ADMIN_NAME = "Owner";

  private static final Logger LOG = LoggerFactory.getLogger(BootstrapAdminService.class);

  private final AdminUserRepository adminUserRepository;
  private final AuditService auditService;
  private final PasswordEncoder passwordEncoder;
  private final BootstrapAdminProperties properties;

  public BootstrapAdminService(
      AdminUserRepository adminUserRepository,
      AuditService auditService,
      PasswordEncoder passwordEncoder,
      BootstrapAdminProperties properties) {
    this.adminUserRepository = adminUserRepository;
    this.auditService = auditService;
    this.passwordEncoder = passwordEncoder;
    this.properties = properties;
  }

  /**
   * Does nothing when an admin exists or the settings are blank.
   *
   * @throws IllegalStateException if an admin is needed but the configured password breaks the
   *     policy
   */
  @Transactional
  public void createFirstAdminIfNoneExists() {
    if (adminUserRepository.anyExist()) {
      return;
    }
    if (!StringUtils.hasText(properties.email()) || !StringUtils.hasText(properties.password())) {
      LOG.warn(
          "No admin exists and none was created: set BOOTSTRAP_ADMIN_EMAIL and"
              + " BOOTSTRAP_ADMIN_PASSWORD");
      return;
    }
    if (!PasswordPolicy.accepts(properties.password())) {
      throw new IllegalStateException(
          "BOOTSTRAP_ADMIN_PASSWORD must have at least %d characters and at most %d bytes"
              .formatted(PasswordPolicy.MIN_CHARACTERS, PasswordPolicy.MAX_BYTES));
    }
    create();
  }

  private void create() {
    AdminUser admin =
        adminUserRepository.save(
            new AdminUser(
                properties.email().strip(),
                passwordEncoder.encode(properties.password()),
                FIRST_ADMIN_NAME,
                AdminRole.OWNER));
    auditService.recordSystemCreation(
        AUDIT_ACTION, AUDIT_ENTITY_TYPE, admin.id(), Map.of("role", admin.role().name()));
    LOG.info("First admin {} created", admin.id());
  }
}
