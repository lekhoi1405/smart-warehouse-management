package com.lekhoi.smart_warehouse.service;

import com.lekhoi.smart_warehouse.domain.dto.AccountDTO;
import com.lekhoi.smart_warehouse.domain.entity.Permission;
import com.lekhoi.smart_warehouse.domain.entity.Role;
import com.lekhoi.smart_warehouse.domain.entity.RolePermission;
import com.lekhoi.smart_warehouse.domain.entity.UserAccount;
import com.lekhoi.smart_warehouse.domain.entity.UserPermissionOverride;
import com.lekhoi.smart_warehouse.domain.entity.UserRole;
import com.lekhoi.smart_warehouse.repository.PermissionRepository;
import com.lekhoi.smart_warehouse.repository.RefreshTokenRepository;
import com.lekhoi.smart_warehouse.repository.RoleRepository;
import com.lekhoi.smart_warehouse.repository.UserAccountRepository;
import com.lekhoi.smart_warehouse.util.constant.AccountStatusEnum;
import com.lekhoi.smart_warehouse.util.constant.RoleStatusEnum;
import com.lekhoi.smart_warehouse.util.error.ExceptionCustom.IdInvalidException;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit test cho AuthorityService – Function56–58 (Lab 2 / Lab 3, SE113).
 * Quy ước tên: functionXX_utcidYY_moTa → sheet FunctionXX, cột UTCIDYY trong Lab2_Final.xlsx;
 * functionXX_extra_moTa là test bổ sung không thuộc UTC nào.
 */
@DisplayName("AuthorityService – Function56–58")
class AuthorityServiceTest {
    private static final class Fixture {
        final UserAccountRepository accounts = mock(UserAccountRepository.class);
        final RoleRepository roles = mock(RoleRepository.class);
        final PermissionRepository permissions = mock(PermissionRepository.class);
        final RefreshTokenRepository refreshTokens = mock(RefreshTokenRepository.class);
        final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        final AuthorityService authority = new AuthorityService(accounts);
        final AccountService service = new AccountService(accounts, roles, permissions, refreshTokens, passwordEncoder, authority);
    }

    private UserAccount account(long id, String username, AccountStatusEnum status) {
        UserAccount a = new UserAccount();
        a.setId(id);
        a.setUsername(username);
        a.setPassword("encoded");
        a.setFullName("User " + username);
        a.setEmail(username + "@example.com");
        a.setPhone("0900000000");
        a.setStatus(status);
        return a;
    }

    private Role role(long id, String name, RoleStatusEnum status) {
        Role r = new Role();
        r.setId(id);
        r.setRoleName(name);
        r.setStatus(status);
        return r;
    }

    private Permission permission(long id, String name) {
        Permission p = new Permission();
        p.setId(id);
        p.setPermissionName(name);
        p.setDescription("Description " + name);
        return p;
    }

    private void addRole(UserAccount account, Role role) {
        UserRole userRole = new UserRole();
        userRole.setAccount(account);
        userRole.setRole(role);
        account.getUserRoles().add(userRole);
    }

    private void addRolePermission(Role role, Permission permission) {
        RolePermission rp = new RolePermission();
        rp.setRole(role);
        rp.setPermission(permission);
        role.getRolePermissions().add(rp);
    }

    private void setCurrentUser(String username) {
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(username, "n/a"));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Function56 · UTCID01 – Username tồn tại")
    void function56_utcid01_loadReturnsResolvedSnapshotForExistingUsername() {
        Fixture f = new Fixture();
        UserAccount target = account(1, "staff", AccountStatusEnum.ACTIVE);
        Role r = role(1, "STAFF", RoleStatusEnum.ACTIVE);
        Permission p = permission(1, "VIEW_STOCK");
        addRolePermission(r, p);
        addRole(target, r);
        when(f.accounts.findByUsername("staff")).thenReturn(Optional.of(target));
        var snapshot = f.authority.load("staff");
        assertEquals(1L, snapshot.id());
        assertEquals(Set.of("STAFF"), snapshot.roleNames());
        assertEquals(Set.of("VIEW_STOCK"), snapshot.permissionNames());
    }

    @Test
    @DisplayName("Function56 · UTCID02 – Username không tồn tại")
    void function56_utcid02_loadRejectsUnknownUsername() {
        Fixture f = new Fixture();
        when(f.accounts.findByUsername("missing")).thenReturn(Optional.empty());
        assertThrows(org.springframework.security.core.userdetails.UsernameNotFoundException.class,
            () -> f.authority.load("missing"));
    }

    @Test
    @DisplayName("Function56 · UTCID03 – Username có khoảng trắng/hoa")
    void function56_utcid03_loadRejectsBoundaryBlankUsernameWhenNotFound() {
        Fixture f = new Fixture();
        when(f.accounts.findByUsername("")).thenReturn(Optional.empty());
        assertThrows(org.springframework.security.core.userdetails.UsernameNotFoundException.class,
            () -> f.authority.load(""));
    }

    @Test
    @DisplayName("Function57 · UTCID01 – Tài khoản ACTIVE")
    void function57_utcid01_loadActiveReturnsActiveAccountSnapshot() {
        Fixture f = new Fixture();
        UserAccount target = account(1, "active", AccountStatusEnum.ACTIVE);
        when(f.accounts.findByUsername("active")).thenReturn(Optional.of(target));
        assertEquals(AccountStatusEnum.ACTIVE, f.authority.loadActive("active").status());
    }

    @Test
    @DisplayName("Function57 · UTCID02 – Tài khoản INACTIVE")
    void function57_utcid02_loadActiveRejectsDisabledAccount() {
        Fixture f = new Fixture();
        when(f.accounts.findByUsername("disabled")).thenReturn(Optional.of(account(2, "disabled", AccountStatusEnum.DISABLED)));
        assertThrows(org.springframework.security.authentication.DisabledException.class,
            () -> f.authority.loadActive("disabled"));
    }

    @Test
    @DisplayName("Function57 · UTCID03 – Tài khoản không tồn tại")
    void function57_utcid03_loadActiveRejectsMissingAccount() {
        Fixture f = new Fixture();
        when(f.accounts.findByUsername("missing")).thenReturn(Optional.empty());
        assertThrows(org.springframework.security.core.userdetails.UsernameNotFoundException.class,
            () -> f.authority.loadActive("missing"));
    }

    @Test
    @DisplayName("Function58 · UTCID01 – Quyền kế thừa từ role ACTIVE")
    void function58_utcid01_resolveCombinesPermissionsFromActiveRoles() {
        Fixture f = new Fixture();
        UserAccount target = account(1, "staff", AccountStatusEnum.ACTIVE);
        Role active = role(1, "STAFF", RoleStatusEnum.ACTIVE);
        addRolePermission(active, permission(1, "VIEW_STOCK"));
        addRole(target, active);
        var snapshot = f.authority.resolve(target);
        assertEquals(Set.of("STAFF"), snapshot.roleNames());
        assertEquals(Set.of("VIEW_STOCK"), snapshot.permissionNames());
    }

    @Test
    @DisplayName("Function58 · UTCID02 – Override GRANT quyền mới")
    void function58_utcid02_resolveAddsGrantedOverride() {
        Fixture f = new Fixture();
        UserAccount target = account(1, "staff", AccountStatusEnum.ACTIVE);
        Permission p = permission(1, "EXPORT_REPORT");
        UserPermissionOverride override = new UserPermissionOverride();
        override.setAccount(target);
        override.setPermission(p);
        override.setGranted(true);
        target.getPermissionOverrides().add(override);
        assertEquals(Set.of("EXPORT_REPORT"), f.authority.resolve(target).permissionNames());
    }

    @Test
    @DisplayName("Function58 · UTCID03 – Override DENY quyền kế thừa")
    void function58_utcid03_resolveRemovesDeniedInheritedPermission() {
        Fixture f = new Fixture();
        UserAccount target = account(1, "staff", AccountStatusEnum.ACTIVE);
        Permission p = permission(1, "VIEW_STOCK");
        Role r = role(1, "STAFF", RoleStatusEnum.ACTIVE);
        addRolePermission(r, p);
        addRole(target, r);
        UserPermissionOverride deny = new UserPermissionOverride();
        deny.setAccount(target);
        deny.setPermission(p);
        deny.setGranted(false);
        target.getPermissionOverrides().add(deny);
        assertTrue(f.authority.resolve(target).permissionNames().isEmpty());
    }

    @Test
    @DisplayName("Function58 · UTCID04 – Role INACTIVE")
    void function58_utcid04_resolveIgnoresInactiveRolePermissions() {
        Fixture f = new Fixture();
        UserAccount target = account(1, "staff", AccountStatusEnum.ACTIVE);
        Role r = role(1, "OLD_ROLE", RoleStatusEnum.INACTIVE);
        addRolePermission(r, permission(1, "OLD_PERMISSION"));
        addRole(target, r);
        var snapshot = f.authority.resolve(target);
        assertTrue(snapshot.roleNames().isEmpty());
        assertTrue(snapshot.permissionNames().isEmpty());
    }

    @Test
    @DisplayName("Function58 · UTCID05 – Account null")
    void function58_utcid05_resolveRejectsNullAccount() {
        Fixture f = new Fixture();
        assertThrows(NullPointerException.class, () -> f.authority.resolve(null));
    }
}
