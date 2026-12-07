package com.saladay.admin.auth;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.saladay.domain.admin.AdminAccount;
import com.saladay.domain.admin.AdminAccountRepository;

/** Back office login against {@code admin_accounts}; the role becomes {@code ROLE_ADMIN} / {@code ROLE_MANAGER}. */
@Service
public class AdminUserDetailsService implements UserDetailsService {

    private final AdminAccountRepository accounts;

    public AdminUserDetailsService(AdminAccountRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) {
        AdminAccount account = accounts.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("unknown admin"));
        return User.withUsername(account.getUsername())
                .password(account.getPasswordHash())
                .roles(account.getRole().name())
                .disabled(!account.isEnabled())
                .build();
    }
}
