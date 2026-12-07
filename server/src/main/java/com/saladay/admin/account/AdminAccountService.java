package com.saladay.admin.account;

import java.time.Instant;
import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.saladay.common.web.ApiException;
import com.saladay.common.web.ErrorCode;
import com.saladay.domain.admin.AdminAccount;
import com.saladay.domain.admin.AdminAccountRepository;
import com.saladay.domain.admin.AdminRole;

/**
 * Back office accounts. Only ADMIN may manage accounts (enforced in {@code SecurityConfig});
 * everyone may change their own password. There is always at least one enabled ADMIN.
 */
@Service
@Transactional
public class AdminAccountService {

    static final int MIN_PASSWORD_LENGTH = 8;

    private final AdminAccountRepository accounts;
    private final PasswordEncoder passwordEncoder;

    public AdminAccountService(AdminAccountRepository accounts, PasswordEncoder passwordEncoder) {
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
    }

    public record AccountRow(Long id, String username, AdminRole role, boolean enabled, Instant createdAt) {
    }

    @Transactional(readOnly = true)
    public List<AccountRow> rows() {
        return accounts.findAllByOrderByUsernameAsc().stream()
                .map(a -> new AccountRow(a.getId(), a.getUsername(), a.getRole(), a.isEnabled(), a.getCreatedAt()))
                .toList();
    }

    public void create(String username, String password, AdminRole role) {
        String name = username == null ? "" : username.strip();
        if (!name.matches("[A-Za-z0-9._-]{3,50}")) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "아이디는 영문·숫자·._- 3~50자로 입력해 주세요.");
        }
        if (accounts.existsByUsername(name)) {
            throw new ApiException(ErrorCode.DUPLICATE_NAME, "이미 있는 아이디입니다.");
        }
        checkPassword(password);
        accounts.save(new AdminAccount(name, passwordEncoder.encode(password), role == null ? AdminRole.MANAGER : role));
    }

    public void changeAccess(Long id, AdminRole role, boolean enabled, String currentUser) {
        AdminAccount account = account(id);
        if (account.getUsername().equals(currentUser) && (role != AdminRole.ADMIN || !enabled)) {
            throw new ApiException(ErrorCode.LAST_ADMIN, "자기 계정의 권한을 낮추거나 끌 수 없습니다.");
        }
        boolean losesAdmin = account.getRole() == AdminRole.ADMIN && account.isEnabled()
                && (role != AdminRole.ADMIN || !enabled);
        if (losesAdmin && accounts.countByRoleAndEnabledTrue(AdminRole.ADMIN) <= 1) {
            throw new ApiException(ErrorCode.LAST_ADMIN);
        }
        account.changeAccess(role, enabled);
    }

    public void resetPassword(Long id, String newPassword) {
        checkPassword(newPassword);
        account(id).changePassword(passwordEncoder.encode(newPassword));
    }

    public void changeOwnPassword(String username, String currentPassword, String newPassword, String confirm) {
        AdminAccount account = accounts.findByUsername(username)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "계정을 찾을 수 없습니다."));
        if (currentPassword == null || !passwordEncoder.matches(currentPassword, account.getPasswordHash())) {
            throw new ApiException(ErrorCode.WRONG_PASSWORD);
        }
        if (newPassword == null || !newPassword.equals(confirm)) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "새 비밀번호와 확인 값이 다릅니다.");
        }
        checkPassword(newPassword);
        account.changePassword(passwordEncoder.encode(newPassword));
    }

    private static void checkPassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH || password.length() > 72
                || password.isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "비밀번호는 8~72자로 입력해 주세요.");
        }
    }

    private AdminAccount account(Long id) {
        return accounts.findById(id).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "계정을 찾을 수 없습니다."));
    }
}
