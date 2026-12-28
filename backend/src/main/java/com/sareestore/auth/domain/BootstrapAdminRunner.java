package com.sareestore.auth.domain;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Runs {@link BootstrapAdminService} at startup. */
@Component
public class BootstrapAdminRunner implements ApplicationRunner {

  private final BootstrapAdminService bootstrapAdminService;

  public BootstrapAdminRunner(BootstrapAdminService bootstrapAdminService) {
    this.bootstrapAdminService = bootstrapAdminService;
  }

  @Override
  public void run(ApplicationArguments args) {
    bootstrapAdminService.createFirstAdminIfNoneExists();
  }
}
