package com.saladay.admin.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.saladay.common.config.AppProperties;
import com.saladay.domain.admin.AdminAccount;
import com.saladay.domain.admin.AdminAccountRepository;
import com.saladay.domain.admin.AdminRole;

/**
 * Creates the first ADMIN account from {@code app.admin.initial-*} while {@code admin_accounts}
 * is empty, so no password hash has to live in a migration. Existing accounts are never touched.
 */
@Component
public class AdminAccountInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminAccountInitializer.class);

    private final AdminAccountRepository accounts;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties.Admin settings;

    public AdminAccountInitializer(AdminAccountRepository accounts, PasswordEncoder passwordEncoder,
                                   AppProperties properties) {
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
        this.settings = properties.admin();
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (accounts.count() > 0) {
            return;
        }
        String password = settings.initialPassword();
        if (password == null || password.isBlank()) {
            log.warn("No admin account exists and ADMIN_PASSWORD is not set: the back office cannot be used. "
                    + "Start once with ADMIN_USERNAME / ADMIN_PASSWORD to create the first admin.");
            return;
        }
        accounts.save(new AdminAccount(settings.initialUsername(), passwordEncoder.encode(password), AdminRole.ADMIN));
        log.info("Created initial admin account '{}'", settings.initialUsername());
    }
}
