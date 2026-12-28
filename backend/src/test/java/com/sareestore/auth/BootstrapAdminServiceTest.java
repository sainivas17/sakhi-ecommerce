package com.sareestore.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sareestore.audit.domain.AuditService;
import com.sareestore.auth.domain.BootstrapAdminProperties;
import com.sareestore.auth.domain.BootstrapAdminService;
import com.sareestore.auth.persistence.AdminUserRepository;
import com.sareestore.support.AbstractPersistenceTest;
import com.sareestore.support.CatalogueRows;
import jakarta.persistence.EntityManager;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

class BootstrapAdminServiceTest extends AbstractPersistenceTest {

  private static final String EMAIL = "First@Example.com";
  private static final String PASSWORD = "long-enough";

  private final AdminUserRepository adminUserRepository;
  private final AuditService auditService;
  private final PasswordEncoder passwordEncoder;
  private final JdbcTemplate jdbcTemplate;

  @Autowired
  BootstrapAdminServiceTest(
      EntityManager entityManager,
      AdminUserRepository adminUserRepository,
      AuditService auditService,
      PasswordEncoder passwordEncoder,
      JdbcTemplate jdbcTemplate) {
    super(entityManager);
    this.adminUserRepository = adminUserRepository;
    this.auditService = auditService;
    this.passwordEncoder = passwordEncoder;
    this.jdbcTemplate = jdbcTemplate;
  }

  @Test
  void createFirstAdmin_whenNoneExists_createsAnOwnerWithABcryptPassword() {
    bootstrap(EMAIL, PASSWORD);

    Map<String, Object> admin = jdbcTemplate.queryForMap("select * from admin_user");
    assertThat(admin).containsEntry("email", "first@example.com").containsEntry("role", "OWNER");
    assertThat((String) admin.get("password_hash")).startsWith("{bcrypt}");
    assertThat(passwordEncoder.matches(PASSWORD, (String) admin.get("password_hash"))).isTrue();
  }

  @Test
  void createFirstAdmin_recordsItInTheAuditLogAsASystemChange() {
    bootstrap(EMAIL, PASSWORD);

    Map<String, Object> entry = jdbcTemplate.queryForMap("select * from audit_log");
    assertThat(entry)
        .containsEntry("action", "ADMIN_USER_CREATED")
        .containsEntry("entity_type", "ADMIN_USER")
        .containsEntry("admin_user_id", null);
  }

  @Test
  void createFirstAdmin_whenAnAdminExists_doesNothing() {
    new CatalogueRows(jdbcTemplate).insertAdmin("existing@example.com", "STAFF");

    bootstrap(EMAIL, PASSWORD);

    assertThat(adminCount()).isEqualTo(1);
  }

  @Test
  void createFirstAdmin_whenNotConfigured_createsNothing() {
    bootstrap("", "");

    assertThat(adminCount()).isZero();
  }

  @ParameterizedTest
  @ValueSource(ints = {9, 73})
  void createFirstAdmin_whenPasswordLengthBreaksThePolicy_failsWithoutRevealingIt(int length) {
    String password = "p".repeat(length);

    assertThatThrownBy(() -> bootstrap(EMAIL, password))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("BOOTSTRAP_ADMIN_PASSWORD")
        .hasMessageNotContaining(password);
  }

  private void bootstrap(String email, String password) {
    new BootstrapAdminService(
            adminUserRepository,
            auditService,
            passwordEncoder,
            new BootstrapAdminProperties(email, password))
        .createFirstAdminIfNoneExists();
    entityManager.flush();
  }

  private Integer adminCount() {
    return jdbcTemplate.queryForObject("select count(*) from admin_user", Integer.class);
  }
}
