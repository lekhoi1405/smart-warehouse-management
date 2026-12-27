package com.lekhoi.smart_warehouse.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.mockito.ArgumentCaptor;

class RemainingAccountAndAuthorityTests {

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

    // Function43: AccountService.handleCreateAccount
    @Test
    void function43_createsAccountWithNormalizedUsernameEncodedPasswordAndActiveRole() {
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
    void function43_persistsEncodedPasswordAndAccountRoleRelationship() {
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
    void function43_rejectsDuplicateUsernameAfterNormalization() {
        Fixture f = new Fixture();
        when(f.accounts.existsByUsername("hoang")).thenReturn(true);
        AccountDTO.CreateRequest req = new AccountDTO.CreateRequest(" HOANG ", "pw", "Hoang", null, null, Set.of("ADMIN"));
        assertThrows(RuntimeException.class, () -> f.service.handleCreateAccount(req));
        verify(f.accounts, never()).save(any());
    }

    @Test
    void function43_rejectsMissingRoleSet() {
        Fixture f = new Fixture();
        when(f.accounts.existsByUsername("hoang")).thenReturn(false);
        AccountDTO.CreateRequest req = new AccountDTO.CreateRequest("hoang", "pw", "Hoang", null, null, Set.of());
        assertThrows(IllegalArgumentException.class, () -> f.service.handleCreateAccount(req));
    }

    @Test
    void function43_rejectsUnknownOrInactiveRole() {
        Fixture f = new Fixture();
        when(f.accounts.existsByUsername("hoang")).thenReturn(false);
        when(f.roles.findByRoleNameIn(Set.of("ADMIN"))).thenReturn(List.of(role(1, "ADMIN", RoleStatusEnum.INACTIVE)));
        AccountDTO.CreateRequest req = new AccountDTO.CreateRequest("hoang", "pw", "Hoang", null, null, Set.of("ADMIN"));
        assertThrows(IllegalArgumentException.class, () -> f.service.handleCreateAccount(req));
        verify(f.accounts, never()).save(any());
    }

    @Test
    void function43_trimsFullNameAndUsernameWithMixedCaseInput() {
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

    // Function44: AccountService.handleGetAccount
    @Test
    void function44_returnsExistingAccountResponse() {
        Fixture f = new Fixture();
        UserAccount target = account(1, "target", AccountStatusEnum.ACTIVE);
        when(f.accounts.findById(1L)).thenReturn(Optional.of(target));
        AccountDTO.Response result = f.service.handleGetAccount(1L);
        assertEquals("target", result.username());
        assertEquals(AccountStatusEnum.ACTIVE, result.status());
    }

    @Test
    void function44_rejectsUnknownAccount() {
        Fixture f = new Fixture();
        when(f.accounts.findById(99L)).thenReturn(Optional.empty());
        assertThrows(IdInvalidException.class, () -> f.service.handleGetAccount(99L));
    }

    @Test
    void function44_rejectsNullIdWithoutReturningWrongAccount() {
        Fixture f = new Fixture();
        when(f.accounts.findById(null)).thenReturn(Optional.empty());
        assertThrows(IdInvalidException.class, () -> f.service.handleGetAccount(null));
    }

    // Function45: AccountService.handleGetAllAccounts
    @Test
    void function45_returnsMultipleAccountsInRepositoryPageOrderIncludingStatuses() {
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
    void function45_returnsSingleAccountPage() {
        Fixture f = new Fixture();
        UserAccount a = account(5, "only", AccountStatusEnum.ACTIVE);
        when(f.accounts.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(a)));
        var result = f.service.handleGetAllAccounts(1, 1);
        assertEquals(1, result.getResult().size());
        assertEquals("only", result.getResult().get(0).username());
    }

    @Test
    void function45_returnsEmptyPageWhenNoAccountsExist() {
        Fixture f = new Fixture();
        when(f.accounts.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));
        assertTrue(f.service.handleGetAllAccounts(1, 20).getResult().isEmpty());
    }

    @Test
    void function45_requestsAscendingIdSortFromRepository() {
        Fixture f = new Fixture();
        when(f.accounts.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        f.service.handleGetAllAccounts(1, 20);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(f.accounts).findAll(captor.capture());
        assertEquals("id: ASC", captor.getValue().getSort().toString());
    }

    @Test
    void function45_includesAccountRoleAndPermissionAssignments() {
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

    // Function46: AccountService.handleGetAllRoles
    @Test
    void function46_mapsRolesAndTheirPermissions() {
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
    void function46_returnsEmptyRoleList() {
        Fixture f = new Fixture();
        when(f.roles.findAll()).thenReturn(List.of());
        assertTrue(f.service.handleGetAllRoles().isEmpty());
    }

    @Test
    void function46_mapsRolesRegardlessOfTheirStoredStatus() {
        Fixture f = new Fixture();
        Role active = role(1, "ADMIN", RoleStatusEnum.ACTIVE);
        Role inactive = role(2, "OLD_ROLE", RoleStatusEnum.INACTIVE);
        when(f.roles.findAll()).thenReturn(List.of(active, inactive));
        var result = f.service.handleGetAllRoles();
        assertEquals(2, result.size());
        assertEquals(Set.of("ADMIN", "OLD_ROLE"), result.stream().map(AccountDTO.RoleResponse::roleName).collect(java.util.stream.Collectors.toSet()));
    }

    // Function47: AccountService.handleGetAllPermissions
    @Test
    void function47_returnsPermissionList() {
        Fixture f = new Fixture();
        when(f.permissions.findAll()).thenReturn(List.of(permission(1, "VIEW_STOCK")));
        var result = f.service.handleGetAllPermissions();
        assertEquals(1, result.size());
        assertEquals("VIEW_STOCK", result.get(0).permissionName());
    }

    @Test
    void function47_returnsEmptyPermissionList() {
        Fixture f = new Fixture();
        when(f.permissions.findAll()).thenReturn(List.of());
        assertTrue(f.service.handleGetAllPermissions().isEmpty());
    }

    @Test
    void function47_mapsPermissionDescription() {
        Fixture f = new Fixture();
        Permission p = permission(1, "EXPORT_REPORT");
        p.setDescription("May export reports");
        when(f.permissions.findAll()).thenReturn(List.of(p));
        assertEquals("May export reports", f.service.handleGetAllPermissions().get(0).description());
    }

    // Function48: AccountService.handleReplaceRoles
    @Test
    void function48_replacesTargetRolesWithActiveRequestedRole() {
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
    void function48_supportsMultipleRequestedRoles() {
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
    void function48_preventsChangingOwnRoles() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        when(f.accounts.findById(1L)).thenReturn(Optional.of(account(1, "admin", AccountStatusEnum.ACTIVE)));
        assertThrows(IllegalStateException.class,
            () -> f.service.handleReplaceRoles(1L, new AccountDTO.UpdateRolesRequest(Set.of("ADMIN"))));
    }

    @Test
    void function48_rejectsUnknownRole() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        when(f.accounts.findById(2L)).thenReturn(Optional.of(account(2, "target", AccountStatusEnum.ACTIVE)));
        when(f.roles.findByRoleNameIn(Set.of("UNKNOWN"))).thenReturn(List.of());
        assertThrows(IllegalArgumentException.class,
            () -> f.service.handleReplaceRoles(2L, new AccountDTO.UpdateRolesRequest(Set.of("UNKNOWN"))));
    }

    @Test
    void function48_rejectsInactiveRole() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        when(f.accounts.findById(2L)).thenReturn(Optional.of(account(2, "target", AccountStatusEnum.ACTIVE)));
        when(f.roles.findByRoleNameIn(Set.of("OLD_ROLE"))).thenReturn(List.of(role(3, "OLD_ROLE", RoleStatusEnum.INACTIVE)));
        assertThrows(IllegalArgumentException.class,
            () -> f.service.handleReplaceRoles(2L, new AccountDTO.UpdateRolesRequest(Set.of("OLD_ROLE"))));
    }

    @Test
    void function48_rejectsMissingTargetAccount() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        when(f.accounts.findById(99L)).thenReturn(Optional.empty());
        assertThrows(IdInvalidException.class,
            () -> f.service.handleReplaceRoles(99L, new AccountDTO.UpdateRolesRequest(Set.of("ADMIN"))));
    }

    // Function49: AccountService.handleReplacePermissions
    @Test
    void function49_grantsPermissionNotInheritedFromRoles() {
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
    void function49_deniesAnInheritedPermissionWhenOmittedFromDesiredSet() {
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
    void function49_updatesExistingOverrideToDesiredValue() {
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
    void function49_preventsChangingOwnPermissions() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        when(f.accounts.findById(1L)).thenReturn(Optional.of(account(1, "admin", AccountStatusEnum.ACTIVE)));
        assertThrows(IllegalStateException.class,
            () -> f.service.handleReplacePermissions(1L, new AccountDTO.UpdatePermissionsRequest(Set.of())));
    }

    @Test
    void function49_rejectsUnknownPermission() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        when(f.accounts.findById(2L)).thenReturn(Optional.of(account(2, "target", AccountStatusEnum.ACTIVE)));
        when(f.permissions.findAll()).thenReturn(List.of());
        assertThrows(IllegalArgumentException.class,
            () -> f.service.handleReplacePermissions(2L, new AccountDTO.UpdatePermissionsRequest(Set.of("UNKNOWN"))));
    }

    @Test
    void function49_rejectsMissingAccount() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        when(f.accounts.findById(99L)).thenReturn(Optional.empty());
        assertThrows(IdInvalidException.class,
            () -> f.service.handleReplacePermissions(99L, new AccountDTO.UpdatePermissionsRequest(Set.of())));
    }

    // Function50: AccountService.handleRevokePermission
    @Test
    void function50_normalizesAndRevokesInheritedPermission() {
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
    void function50_rejectsUnknownPermissionName() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        when(f.accounts.findById(2L)).thenReturn(Optional.of(account(2, "target", AccountStatusEnum.ACTIVE)));
        when(f.permissions.findByPermissionName("NO_PERMISSION")).thenReturn(Optional.empty());
        assertThrows(IdInvalidException.class, () -> f.service.handleRevokePermission(2L, "no_permission"));
    }

    @Test
    void function50_rejectsPermissionNotCurrentlyAssigned() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        UserAccount target = account(2, "target", AccountStatusEnum.ACTIVE);
        Permission p = permission(1, "VIEW_STOCK");
        when(f.accounts.findById(2L)).thenReturn(Optional.of(target));
        when(f.permissions.findByPermissionName("VIEW_STOCK")).thenReturn(Optional.of(p));
        assertThrows(IllegalStateException.class, () -> f.service.handleRevokePermission(2L, "VIEW_STOCK"));
    }

    @Test
    void function50_preventsRevokingOwnPermission() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        when(f.accounts.findById(1L)).thenReturn(Optional.of(account(1, "admin", AccountStatusEnum.ACTIVE)));
        assertThrows(IllegalStateException.class, () -> f.service.handleRevokePermission(1L, "VIEW_STOCK"));
    }

    @Test
    void function50_rejectsBlankPermissionName() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        when(f.accounts.findById(2L)).thenReturn(Optional.of(account(2, "target", AccountStatusEnum.ACTIVE)));
        when(f.permissions.findByPermissionName("")).thenReturn(Optional.empty());
        assertThrows(IdInvalidException.class, () -> f.service.handleRevokePermission(2L, "   "));
    }

    // Function51: AccountService.handleUpdateStatus
    @Test
    void function51_disablesOtherAccountAndDeletesRefreshTokens() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        UserAccount target = account(2, "target", AccountStatusEnum.ACTIVE);
        when(f.accounts.findById(2L)).thenReturn(Optional.of(target));
        var result = f.service.handleUpdateStatus(2L, new AccountDTO.UpdateStatusRequest(AccountStatusEnum.DISABLED));
        assertEquals(AccountStatusEnum.DISABLED, result.status());
        verify(f.refreshTokens).deleteByAccountId(2L);
    }

    @Test
    void function51_activatesAccountWithoutDeletingRefreshTokens() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        UserAccount target = account(2, "target", AccountStatusEnum.DISABLED);
        when(f.accounts.findById(2L)).thenReturn(Optional.of(target));
        var result = f.service.handleUpdateStatus(2L, new AccountDTO.UpdateStatusRequest(AccountStatusEnum.ACTIVE));
        assertEquals(AccountStatusEnum.ACTIVE, result.status());
        verify(f.refreshTokens, never()).deleteByAccountId(anyLong());
    }

    @Test
    void function51_preventsChangingOwnStatus() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        when(f.accounts.findById(1L)).thenReturn(Optional.of(account(1, "admin", AccountStatusEnum.ACTIVE)));
        assertThrows(IllegalStateException.class,
            () -> f.service.handleUpdateStatus(1L, new AccountDTO.UpdateStatusRequest(AccountStatusEnum.DISABLED)));
    }

    @Test
    void function51_rejectsMissingAccount() {
        Fixture f = new Fixture();
        setCurrentUser("admin");
        when(f.accounts.findById(99L)).thenReturn(Optional.empty());
        assertThrows(IdInvalidException.class,
            () -> f.service.handleUpdateStatus(99L, new AccountDTO.UpdateStatusRequest(AccountStatusEnum.DISABLED)));
    }

    // Function56-58: AuthorityService.load, loadActive, resolve
    @Test
    void function56_loadReturnsResolvedSnapshotForExistingUsername() {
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
    void function56_loadRejectsUnknownUsername() {
        Fixture f = new Fixture();
        when(f.accounts.findByUsername("missing")).thenReturn(Optional.empty());
        assertThrows(org.springframework.security.core.userdetails.UsernameNotFoundException.class,
            () -> f.authority.load("missing"));
    }

    @Test
    void function56_loadRejectsBoundaryBlankUsernameWhenNotFound() {
        Fixture f = new Fixture();
        when(f.accounts.findByUsername("")).thenReturn(Optional.empty());
        assertThrows(org.springframework.security.core.userdetails.UsernameNotFoundException.class,
            () -> f.authority.load(""));
    }

    @Test
    void function57_loadActiveReturnsActiveAccountSnapshot() {
        Fixture f = new Fixture();
        UserAccount target = account(1, "active", AccountStatusEnum.ACTIVE);
        when(f.accounts.findByUsername("active")).thenReturn(Optional.of(target));
        assertEquals(AccountStatusEnum.ACTIVE, f.authority.loadActive("active").status());
    }

    @Test
    void function57_loadActiveRejectsDisabledAccount() {
        Fixture f = new Fixture();
        when(f.accounts.findByUsername("disabled")).thenReturn(Optional.of(account(2, "disabled", AccountStatusEnum.DISABLED)));
        assertThrows(org.springframework.security.authentication.DisabledException.class,
            () -> f.authority.loadActive("disabled"));
    }

    @Test
    void function57_loadActiveRejectsMissingAccount() {
        Fixture f = new Fixture();
        when(f.accounts.findByUsername("missing")).thenReturn(Optional.empty());
        assertThrows(org.springframework.security.core.userdetails.UsernameNotFoundException.class,
            () -> f.authority.loadActive("missing"));
    }

    @Test
    void function58_resolveCombinesPermissionsFromActiveRoles() {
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
    void function58_resolveAddsGrantedOverride() {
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
    void function58_resolveRemovesDeniedInheritedPermission() {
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
    void function58_resolveIgnoresInactiveRolePermissions() {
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
    void function58_resolveRejectsNullAccount() {
        Fixture f = new Fixture();
        assertThrows(NullPointerException.class, () -> f.authority.resolve(null));
    }
}
