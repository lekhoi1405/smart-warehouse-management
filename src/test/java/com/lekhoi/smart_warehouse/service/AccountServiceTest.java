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
 * Unit test cho AccountService – Function43–51 (Lab 2 / Lab 3, SE113).
 * Quy ước tên: functionXX_utcidYY_moTa → sheet FunctionXX, cột UTCIDYY trong Lab2_Final.xlsx;
 * functionXX_extra_moTa là test bổ sung không thuộc UTC nào.
 */
@DisplayName("AccountService – Function43–51")
class AccountServiceTest {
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
    @DisplayName("Function43 · UTCID01 – Tạo tài khoản hợp lệ")
    void function43_utcid01_createsAccountWithNormalizedUsernameEncodedPasswordAndActiveRole() {
        Fixture f = new Fixture();
        Role activeRole = role(1, "WAREHOUSE_STAFF", RoleStatusEnum.ACTIVE);
        when(f.accounts.existsByUsername("hoang")).thenReturn(false);
        when(f.roles.findByRoleNameIn(Set.of("WAREHOUSE_STAFF"))).thenReturn(List.of(activeRole));
        when(f.passwordEncoder.encode("secret")).thenReturn("hashed-secret");
        when(f.accounts.save(any(UserAccount.class))).thenAnswer(inv -> inv.getArgument(0));

        AccountDTO.CreateRequest req = new AccountDTO.CreateRequest(
            " Hoang ", "secret", " Hoang Dang ", "hoang@example.com", "0900000000", Set.of("warehouse_staff"));
        AccountDTO.Response result = f.service.handleCreateAccount(req);

        assertEquals("hoang", result.username());
        assertEquals(AccountStatusEnum.ACTIVE, result.status());
        assertEquals(Set.of("WAREHOUSE_STAFF"), result.roleNames());
        assertEquals("hoang", result.username());
    }

    @Test
    @DisplayName("Function43 · UTCID01 – Tạo tài khoản hợp lệ")
    void function43_utcid01_persistsEncodedPasswordAndAccountRoleRelationship() {
        Fixture f = new Fixture();
        Role activeRole = role(1, "WAREHOUSE_STAFF", RoleStatusEnum.ACTIVE);
        when(f.accounts.existsByUsername("hoang")).thenReturn(false);
        when(f.roles.findByRoleNameIn(Set.of("WAREHOUSE_STAFF"))).thenReturn(List.of(activeRole));
        when(f.passwordEncoder.encode("secret")).thenReturn("hashed-secret");
        when(f.accounts.save(any(UserAccount.class))).thenAnswer(inv -> inv.getArgument(0));

        f.service.handleCreateAccount(new AccountDTO.CreateRequest(
            "hoang", "secret", "Hoang", "hoang@example.com", "0900000000", Set.of("WAREHOUSE_STAFF")));

        ArgumentCaptor<UserAccount> captor = ArgumentCaptor.forClass(UserAccount.class);
        verify(f.accounts).save(captor.capture());
        assertEquals("hashed-secret", captor.getValue().getPassword());
        assertEquals(1, captor.getValue().getUserRoles().size());
        assertSame(activeRole, captor.getValue().getUserRoles().iterator().next().getRole());
    }

    @Test
    @DisplayName("Function43 · UTCID02, UTCID06 – Username có khoảng trắng/hoa thường / Họ tên có khoảng trắng đầu/cuối")
    void function43_utcid02_06_trimsFullNameAndUsernameWithMixedCaseInput() {
        Fixture f = new Fixture();
        Role activeRole = role(1, "ADMIN", RoleStatusEnum.ACTIVE);
        when(f.accounts.existsByUsername("admin.user")).thenReturn(false);
        when(f.roles.findByRoleNameIn(Set.of("ADMIN"))).thenReturn(List.of(activeRole));
        when(f.passwordEncoder.encode(anyString())).thenReturn("encoded");
        when(f.accounts.save(any(UserAccount.class))).thenAnswer(inv -> inv.getArgument(0));
        AccountDTO.Response result = f.service.handleCreateAccount(new AccountDTO.CreateRequest(
            " Admin.User ", "pw", " Admin User ", null, null, Set.of("admin")));
        assertEquals("admin.user", result.username());
        assertEquals("Admin User", result.fullName());
    }

    @Test
    @DisplayName("Function43 · UTCID03 – Username trùng sau chuẩn hóa")
    void function43_utcid03_rejectsDuplicateUsernameAfterNormalization() {
        Fixture f = new Fixture();
        when(f.accounts.existsByUsername("hoang")).thenReturn(true);
        AccountDTO.CreateRequest req = new AccountDTO.CreateRequest(" HOANG ", "pw", "Hoang", null, null, Set.of("ADMIN"));
        assertThrows(RuntimeException.class, () -> f.service.handleCreateAccount(req));
        verify(f.accounts, never()).save(any());
    }

    @Test
    @DisplayName("Function43 · UTCID04 – Không có vai trò yêu cầu")
    void function43_utcid04_rejectsMissingRoleSet() {
        Fixture f = new Fixture();
        when(f.accounts.existsByUsername("hoang")).thenReturn(false);
        AccountDTO.CreateRequest req = new AccountDTO.CreateRequest("hoang", "pw", "Hoang", null, null, Set.of());
        assertThrows(IllegalArgumentException.class, () -> f.service.handleCreateAccount(req));
    }

    @Test
    @DisplayName("Function43 · UTCID05 – Tên vai trò không tồn tại/không ACTIVE")
    void function43_utcid05_rejectsUnknownOrInactiveRole() {
        Fixture f = new Fixture();
        when(f.accounts.existsByUsername("hoang")).thenReturn(false);
        when(f.roles.findByRoleNameIn(Set.of("ADMIN"))).thenReturn(List.of(role(1, "ADMIN", RoleStatusEnum.INACTIVE)));
        AccountDTO.CreateRequest req = new AccountDTO.CreateRequest("hoang", "pw", "Hoang", null, null, Set.of("ADMIN"));
        assertThrows(IllegalArgumentException.class, () -> f.service.handleCreateAccount(req));
        verify(f.accounts, never()).save(any());
    }

    @Test
    @DisplayName("Function44 · UTCID01 – Tài khoản tồn tại")
    void function44_utcid01_returnsExistingAccountResponse() {
        Fixture f = new Fixture();
        UserAccount target = account(1, "target", AccountStatusEnum.ACTIVE);
        when(f.accounts.findById(1L)).thenReturn(Optional.of(target));
        AccountDTO.Response result = f.service.handleGetAccount(1L);
        assertEquals("target", result.username());
        assertEquals(AccountStatusEnum.ACTIVE, result.status());
    }

    @Test
    @DisplayName("Function44 · UTCID02 – Tài khoản không tồn tại")
    void function44_utcid02_rejectsUnknownAccount() {
        Fixture f = new Fixture();
        when(f.accounts.findById(99L)).thenReturn(Optional.empty());
        assertThrows(IdInvalidException.class, () -> f.service.handleGetAccount(99L));
    }

    @Test
    @DisplayName("Function44 · UTCID03 – ID null")
    void function44_utcid03_rejectsNullIdWithoutReturningWrongAccount() {
        Fixture f = new Fixture();
        when(f.accounts.findById(null)).thenReturn(Optional.empty());
        assertThrows(IdInvalidException.class, () -> f.service.handleGetAccount(null));
    }

    @Test
    @DisplayName("Function45 · UTCID01, UTCID05 – Danh sách nhiều tài khoản với các trạng thái khác nhau / Danh sách gồm tài khoản INACTIVE")
    void function45_utcid01_05_returnsMultipleAccountsInRepositoryPageOrderIncludingStatuses() {
        Fixture f = new Fixture();
        UserAccount a1 = account(1, "a1", AccountStatusEnum.ACTIVE);
        UserAccount a2 = account(2, "a2", AccountStatusEnum.DISABLED);
        when(f.accounts.findAll(any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(a1, a2)));
        var result = f.service.handleGetAllAccounts(1, 20);
        assertEquals(2, result.getResult().size());
        assertEquals(1L, result.getResult().get(0).id());
        assertEquals(AccountStatusEnum.DISABLED, result.getResult().get(1).status());
    }

    @Test
    @DisplayName("Function45 · UTCID01 – Danh sách nhiều tài khoản với các trạng thái khác nhau")
    void function45_utcid01_requestsAscendingIdSortFromRepository() {
        Fixture f = new Fixture();
        when(f.accounts.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        f.service.handleGetAllAccounts(1, 20);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(f.accounts).findAll(captor.capture());
        assertEquals("id: ASC", captor.getValue().getSort().toString());
    }

    @Test
    @DisplayName("Function45 · UTCID02 – Chỉ có một tài khoản")
    void function45_utcid02_returnsSingleAccountPage() {
        Fixture f = new Fixture();
        UserAccount a = account(5, "only", AccountStatusEnum.ACTIVE);
        when(f.accounts.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(a)));
        var result = f.service.handleGetAllAccounts(1, 1);
        assertEquals(1, result.getResult().size());
        assertEquals("only", result.getResult().get(0).username());
    }

    @Test
    @DisplayName("Function45 · UTCID03 – Không có tài khoản")
    void function45_utcid03_returnsEmptyPageWhenNoAccountsExist() {
        Fixture f = new Fixture();
        when(f.accounts.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));
        assertTrue(f.service.handleGetAllAccounts(1, 20).getResult().isEmpty());
    }

    @Test
    @DisplayName("Function45 · UTCID04 – Tài khoản có vai trò và quyền đã gán")
    void function45_utcid04_includesAccountRoleAndPermissionAssignments() {
        Fixture f = new Fixture();
        UserAccount a = account(1, "staff", AccountStatusEnum.ACTIVE);
        Role r = role(1, "WAREHOUSE_STAFF", RoleStatusEnum.ACTIVE);
        Permission p = permission(1, "VIEW_INVENTORY");
        addRolePermission(r, p);
        addRole(a, r);
        when(f.accounts.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(a)));
        var result = f.service.handleGetAllAccounts(1, 20);
        assertEquals(Set.of("WAREHOUSE_STAFF"), result.getResult().get(0).roleNames());
        assertEquals(Set.of("VIEW_INVENTORY"), result.getResult().get(0).permissionNames());
    }

    @Test
    @DisplayName("Function46 · UTCID01 – Có vai trò")
    void function46_utcid01_mapsRolesAndTheirPermissions() {
        Fixture f = new Fixture();
        Role r = role(1, "ADMIN", RoleStatusEnum.ACTIVE);
        addRolePermission(r, permission(1, "MANAGE_USERS"));
        when(f.roles.findAll()).thenReturn(List.of(r));
        var result = f.service.handleGetAllRoles();
        assertEquals(1, result.size());
        assertEquals("ADMIN", result.get(0).roleName());
        assertEquals(Set.of("MANAGE_USERS"), result.get(0).permissionNames());
    }

    @Test
    @DisplayName("Function46 · UTCID02 – Danh sách rỗng")
    void function46_utcid02_returnsEmptyRoleList() {
        Fixture f = new Fixture();
        when(f.roles.findAll()).thenReturn(List.of());
        assertTrue(f.service.handleGetAllRoles().isEmpty());
    }

    @Test
    @DisplayName("Function46 · UTCID03 – Vai trò có trạng thái")
    void function46_utcid03_mapsRolesRegardlessOfTheirStoredStatus() {
        Fixture f = new Fixture();
        Role active = role(1, "ADMIN", RoleStatusEnum.ACTIVE);
        Role inactive = role(2, "OLD_ROLE", RoleStatusEnum.INACTIVE);
        when(f.roles.findAll()).thenReturn(List.of(active, inactive));
        var result = f.service.handleGetAllRoles();
        assertEquals(2, result.size());
        assertEquals(Set.of("ADMIN", "OLD_ROLE"), result.stream().map(AccountDTO.RoleResponse::roleName).collect(java.util.stream.Collectors.toSet()));
    }

    @Test
    @DisplayName("Function47 · UTCID01 – Có quyền")
    void function47_utcid01_returnsPermissionList() {
        Fixture f = new Fixture();
        when(f.permissions.findAll()).thenReturn(List.of(permission(1, "VIEW_STOCK")));
        var result = f.service.handleGetAllPermissions();
        assertEquals(1, result.size());
        assertEquals("VIEW_STOCK", result.get(0).permissionName());
    }

    @Test
    @DisplayName("Function47 · UTCID02 – Danh sách rỗng")
    void function47_utcid02_returnsEmptyPermissionList() {
        Fixture f = new Fixture();
        when(f.permissions.findAll()).thenReturn(List.of());
        assertTrue(f.service.handleGetAllPermissions().isEmpty());
    }

    @Test
    @DisplayName("Function47 · UTCID03 – Tên quyền và mô tả")
    void function47_utcid03_mapsPermissionDescription() {
        Fixture f = new Fixture();
        Permission p = permission(1, "EXPORT_REPORT");
        p.setDescription("May export reports");
        when(f.permissions.findAll()).thenReturn(List.of(p));
        assertEquals("May export reports", f.service.handleGetAllPermissions().get(0).description());
    }

    @Test
    @DisplayName("Function48 · UTCID01 – Thay vai trò hợp lệ")
    void function48_utcid01_replacesTargetRolesWithActiveRequestedRole() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        UserAccount target = account(2, "target", AccountStatusEnum.ACTIVE);
        addRole(target, role(1, "OLD_ROLE", RoleStatusEnum.ACTIVE));
        Role replacement = role(2, "WAREHOUSE_MANAGER", RoleStatusEnum.ACTIVE);
        when(f.accounts.findById(2L)).thenReturn(Optional.of(target));
        when(f.roles.findByRoleNameIn(Set.of("WAREHOUSE_MANAGER"))).thenReturn(List.of(replacement));
        var result = f.service.handleReplaceRoles(2L, new AccountDTO.UpdateRolesRequest(Set.of("warehouse_manager")));
        assertEquals(Set.of("WAREHOUSE_MANAGER"), result.roleNames());
    }

    @Test
    @DisplayName("Function48 · UTCID02 – Thay bằng nhiều vai trò")
    void function48_utcid02_supportsMultipleRequestedRoles() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        UserAccount target = account(2, "target", AccountStatusEnum.ACTIVE);
        Role r1 = role(1, "WAREHOUSE_STAFF", RoleStatusEnum.ACTIVE);
        Role r2 = role(2, "WAREHOUSE_MANAGER", RoleStatusEnum.ACTIVE);
        when(f.accounts.findById(2L)).thenReturn(Optional.of(target));
        when(f.roles.findByRoleNameIn(Set.of("WAREHOUSE_STAFF", "WAREHOUSE_MANAGER"))).thenReturn(List.of(r1, r2));
        var result = f.service.handleReplaceRoles(2L, new AccountDTO.UpdateRolesRequest(Set.of("warehouse_staff", "warehouse_manager")));
        assertEquals(Set.of("WAREHOUSE_STAFF", "WAREHOUSE_MANAGER"), result.roleNames());
    }

    @Test
    @DisplayName("Function48 · UTCID03 – Tự thay đổi vai trò của mình")
    void function48_utcid03_preventsChangingOwnRoles() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        when(f.accounts.findById(1L)).thenReturn(Optional.of(account(1, "admin", AccountStatusEnum.ACTIVE)));
        assertThrows(IllegalStateException.class,
            () -> f.service.handleReplaceRoles(1L, new AccountDTO.UpdateRolesRequest(Set.of("ADMIN"))));
    }

    @Test
    @DisplayName("Function48 · UTCID04 – Vai trò không tồn tại")
    void function48_utcid04_rejectsUnknownRole() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        when(f.accounts.findById(2L)).thenReturn(Optional.of(account(2, "target", AccountStatusEnum.ACTIVE)));
        when(f.roles.findByRoleNameIn(Set.of("UNKNOWN"))).thenReturn(List.of());
        assertThrows(IllegalArgumentException.class,
            () -> f.service.handleReplaceRoles(2L, new AccountDTO.UpdateRolesRequest(Set.of("UNKNOWN"))));
    }

    @Test
    @DisplayName("Function48 · UTCID05 – Vai trò INACTIVE")
    void function48_utcid05_rejectsInactiveRole() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        when(f.accounts.findById(2L)).thenReturn(Optional.of(account(2, "target", AccountStatusEnum.ACTIVE)));
        when(f.roles.findByRoleNameIn(Set.of("OLD_ROLE"))).thenReturn(List.of(role(3, "OLD_ROLE", RoleStatusEnum.INACTIVE)));
        assertThrows(IllegalArgumentException.class,
            () -> f.service.handleReplaceRoles(2L, new AccountDTO.UpdateRolesRequest(Set.of("OLD_ROLE"))));
    }

    @Test
    @DisplayName("Function48 · UTCID06 – Tài khoản đích không tồn tại")
    void function48_utcid06_rejectsMissingTargetAccount() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        when(f.accounts.findById(99L)).thenReturn(Optional.empty());
        assertThrows(IdInvalidException.class,
            () -> f.service.handleReplaceRoles(99L, new AccountDTO.UpdateRolesRequest(Set.of("ADMIN"))));
    }

    @Test
    @DisplayName("Function49 · UTCID01 – Cấp thêm quyền trực tiếp")
    void function49_utcid01_grantsPermissionNotInheritedFromRoles() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        UserAccount target = account(2, "target", AccountStatusEnum.ACTIVE);
        Permission grant = permission(1, "VIEW_REPORT");
        when(f.accounts.findById(2L)).thenReturn(Optional.of(target));
        when(f.permissions.findAll()).thenReturn(List.of(grant));
        var result = f.service.handleReplacePermissions(2L, new AccountDTO.UpdatePermissionsRequest(Set.of("view_report")));
        assertEquals(Set.of("VIEW_REPORT"), result.permissionNames());
        assertTrue(target.getPermissionOverrides().stream().anyMatch(o -> o.isGranted() && o.getPermission() == grant));
    }

    @Test
    @DisplayName("Function49 · UTCID02 – Gỡ quyền kế thừa bằng DENY")
    void function49_utcid02_deniesAnInheritedPermissionWhenOmittedFromDesiredSet() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        UserAccount target = account(2, "target", AccountStatusEnum.ACTIVE);
        Permission inherited = permission(1, "VIEW_STOCK");
        Role r = role(1, "STAFF", RoleStatusEnum.ACTIVE);
        addRolePermission(r, inherited);
        addRole(target, r);
        when(f.accounts.findById(2L)).thenReturn(Optional.of(target));
        when(f.permissions.findAll()).thenReturn(List.of(inherited));
        var result = f.service.handleReplacePermissions(2L, new AccountDTO.UpdatePermissionsRequest(Set.of()));
        assertTrue(result.permissionNames().isEmpty());
        assertTrue(target.getPermissionOverrides().stream().anyMatch(o -> !o.isGranted()));
    }

    @Test
    @DisplayName("Function49 · UTCID03 – Xóa override không cần thiết")
    void function49_utcid03_updatesExistingOverrideToDesiredValue() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        UserAccount target = account(2, "target", AccountStatusEnum.ACTIVE);
        Permission p = permission(1, "VIEW_STOCK");
        UserPermissionOverride old = new UserPermissionOverride();
        old.setAccount(target);
        old.setPermission(p);
        old.setGranted(false);
        target.getPermissionOverrides().add(old);
        when(f.accounts.findById(2L)).thenReturn(Optional.of(target));
        when(f.permissions.findAll()).thenReturn(List.of(p));
        var result = f.service.handleReplacePermissions(2L, new AccountDTO.UpdatePermissionsRequest(Set.of("VIEW_STOCK")));
        assertTrue(old.isGranted());
        assertEquals(Set.of("VIEW_STOCK"), result.permissionNames());
    }

    @Test
    @DisplayName("Function49 · UTCID04 – Tự sửa quyền của mình")
    void function49_utcid04_preventsChangingOwnPermissions() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        when(f.accounts.findById(1L)).thenReturn(Optional.of(account(1, "admin", AccountStatusEnum.ACTIVE)));
        assertThrows(IllegalStateException.class,
            () -> f.service.handleReplacePermissions(1L, new AccountDTO.UpdatePermissionsRequest(Set.of())));
    }

    @Test
    @DisplayName("Function49 · UTCID05 – Quyền không tồn tại")
    void function49_utcid05_rejectsUnknownPermission() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        when(f.accounts.findById(2L)).thenReturn(Optional.of(account(2, "target", AccountStatusEnum.ACTIVE)));
        when(f.permissions.findAll()).thenReturn(List.of());
        assertThrows(IllegalArgumentException.class,
            () -> f.service.handleReplacePermissions(2L, new AccountDTO.UpdatePermissionsRequest(Set.of("UNKNOWN"))));
    }

    @Test
    @DisplayName("Function49 · UTCID06 – Tài khoản không tồn tại")
    void function49_utcid06_rejectsMissingAccount() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        when(f.accounts.findById(99L)).thenReturn(Optional.empty());
        assertThrows(IdInvalidException.class,
            () -> f.service.handleReplacePermissions(99L, new AccountDTO.UpdatePermissionsRequest(Set.of())));
    }

    @Test
    @DisplayName("Function50 · UTCID01 – Thu hồi quyền hiện có")
    void function50_utcid01_normalizesAndRevokesInheritedPermission() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        UserAccount target = account(2, "target", AccountStatusEnum.ACTIVE);
        Permission p = permission(1, "VIEW_STOCK");
        Role r = role(1, "STAFF", RoleStatusEnum.ACTIVE);
        addRolePermission(r, p);
        addRole(target, r);
        when(f.accounts.findById(2L)).thenReturn(Optional.of(target));
        when(f.permissions.findByPermissionName("VIEW_STOCK")).thenReturn(Optional.of(p));
        var result = f.service.handleRevokePermission(2L, " view_stock ");
        assertTrue(result.permissionNames().isEmpty());
        assertTrue(target.getPermissionOverrides().stream().anyMatch(o -> !o.isGranted()));
    }

    @Test
    @DisplayName("Function50 · UTCID02 – Quyền không tồn tại")
    void function50_utcid02_rejectsUnknownPermissionName() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        when(f.accounts.findById(2L)).thenReturn(Optional.of(account(2, "target", AccountStatusEnum.ACTIVE)));
        when(f.permissions.findByPermissionName("NO_PERMISSION")).thenReturn(Optional.empty());
        assertThrows(IdInvalidException.class, () -> f.service.handleRevokePermission(2L, "no_permission"));
    }

    @Test
    @DisplayName("Function50 · UTCID03 – Tài khoản chưa có quyền đó")
    void function50_utcid03_rejectsPermissionNotCurrentlyAssigned() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        UserAccount target = account(2, "target", AccountStatusEnum.ACTIVE);
        Permission p = permission(1, "VIEW_STOCK");
        when(f.accounts.findById(2L)).thenReturn(Optional.of(target));
        when(f.permissions.findByPermissionName("VIEW_STOCK")).thenReturn(Optional.of(p));
        assertThrows(IllegalStateException.class, () -> f.service.handleRevokePermission(2L, "VIEW_STOCK"));
    }

    @Test
    @DisplayName("Function50 · UTCID04 – Tự thu hồi quyền của mình")
    void function50_utcid04_preventsRevokingOwnPermission() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        when(f.accounts.findById(1L)).thenReturn(Optional.of(account(1, "admin", AccountStatusEnum.ACTIVE)));
        assertThrows(IllegalStateException.class, () -> f.service.handleRevokePermission(1L, "VIEW_STOCK"));
    }

    @Test
    @DisplayName("Function50 · UTCID05 – Tên quyền blank")
    void function50_utcid05_rejectsBlankPermissionName() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        when(f.accounts.findById(2L)).thenReturn(Optional.of(account(2, "target", AccountStatusEnum.ACTIVE)));
        when(f.permissions.findByPermissionName("")).thenReturn(Optional.empty());
        assertThrows(IdInvalidException.class, () -> f.service.handleRevokePermission(2L, "   "));
    }

    @Test
    @DisplayName("Function51 · UTCID01 – Vô hiệu hóa tài khoản khác")
    void function51_utcid01_disablesOtherAccountAndDeletesRefreshTokens() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        UserAccount target = account(2, "target", AccountStatusEnum.ACTIVE);
        when(f.accounts.findById(2L)).thenReturn(Optional.of(target));
        var result = f.service.handleUpdateStatus(2L, new AccountDTO.UpdateStatusRequest(AccountStatusEnum.DISABLED));
        assertEquals(AccountStatusEnum.DISABLED, result.status());
        verify(f.refreshTokens).deleteByAccountId(2L);
    }

    @Test
    @DisplayName("Function51 · UTCID02 – Kích hoạt tài khoản")
    void function51_utcid02_activatesAccountWithoutDeletingRefreshTokens() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        UserAccount target = account(2, "target", AccountStatusEnum.DISABLED);
        when(f.accounts.findById(2L)).thenReturn(Optional.of(target));
        var result = f.service.handleUpdateStatus(2L, new AccountDTO.UpdateStatusRequest(AccountStatusEnum.ACTIVE));
        assertEquals(AccountStatusEnum.ACTIVE, result.status());
        verify(f.refreshTokens, never()).deleteByAccountId(anyLong());
    }

    @Test
    @DisplayName("Function51 · UTCID03 – Tự đổi trạng thái")
    void function51_utcid03_preventsChangingOwnStatus() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        when(f.accounts.findById(1L)).thenReturn(Optional.of(account(1, "admin", AccountStatusEnum.ACTIVE)));
        assertThrows(IllegalStateException.class,
            () -> f.service.handleUpdateStatus(1L, new AccountDTO.UpdateStatusRequest(AccountStatusEnum.DISABLED)));
    }

    @Test
    @DisplayName("Function51 · UTCID04 – Tài khoản không tồn tại")
    void function51_utcid04_rejectsMissingAccount() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        when(f.accounts.findById(99L)).thenReturn(Optional.empty());
        assertThrows(IdInvalidException.class,
            () -> f.service.handleUpdateStatus(99L, new AccountDTO.UpdateStatusRequest(AccountStatusEnum.DISABLED)));
    }
}
