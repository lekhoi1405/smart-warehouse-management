package com.lekhoi.smart_warehouse.service;

import com.lekhoi.smart_warehouse.domain.dto.AccountDTO;
import com.lekhoi.smart_warehouse.domain.dto.AuthDTO;
import com.lekhoi.smart_warehouse.domain.entity.RefreshToken;
import com.lekhoi.smart_warehouse.domain.entity.UserAccount;
import com.lekhoi.smart_warehouse.repository.RefreshTokenRepository;
import com.lekhoi.smart_warehouse.repository.UserAccountRepository;
import com.lekhoi.smart_warehouse.util.constant.AccountStatusEnum;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit test cho AuthService – Function52–55 (Lab 2 / Lab 3, SE113).
 * Quy ước tên: functionXX_utcidYY_moTa → sheet FunctionXX, cột UTCIDYY trong Lab2_Final.xlsx;
 * functionXX_extra_moTa là test bổ sung không thuộc UTC nào.
 */
@DisplayName("AuthService – Function52–55")
class AuthServiceTest {
    private static final class Fixture {
        final AuthenticationManager authenticationManager = mock(AuthenticationManager.class);
        final JwtTokenService jwtTokenService = mock(JwtTokenService.class);
        final AuthorityService authorityService = mock(AuthorityService.class);
        final UserAccountRepository accountRepository = mock(UserAccountRepository.class);
        final RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
        final AuthService service = new AuthService(
            authenticationManager,
            jwtTokenService,
            authorityService,
            accountRepository,
            refreshTokenRepository
        );

        Fixture() {
            ReflectionTestUtils.setField(service, "refreshTokenValidity", 3600L);
            ReflectionTestUtils.setField(service, "cookieSecure", false);
            ReflectionTestUtils.setField(service, "cookieSameSite", "Lax");
        }
    }

    private UserAccount account(long id, String username, AccountStatusEnum status) {
        UserAccount account = new UserAccount();
        account.setId(id);
        account.setUsername(username);
        account.setPassword("encoded-password");
        account.setFullName("Full " + username);
        account.setEmail(username + "@example.com");
        account.setPhone("0900000000");
        account.setStatus(status);
        return account;
    }

    private AuthorityService.Snapshot snapshot(UserAccount account) {
        return new AuthorityService.Snapshot(
            account.getId(), account.getUsername(), account.getFullName(), account.getPassword(),
            account.getStatus(), Set.of("WAREHOUSE_STAFF"), Set.of("VIEW_INVENTORY")
        );
    }

    private void authenticateSuccessfully(Fixture f, String username, String password) {
        when(f.authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
            .thenReturn(new UsernamePasswordAuthenticationToken(username, password));
    }

    private RefreshToken refreshToken(String token, UserAccount account, Instant expiry, boolean revoked) {
        RefreshToken refresh = new RefreshToken();
        refresh.setToken(token);
        refresh.setAccount(account);
        refresh.setExpiryDate(expiry);
        refresh.setRevoked(revoked);
        return refresh;
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Function52 · UTCID01 – Đăng nhập hợp lệ")
    void function52_utcid01_createsSessionForValidActiveAccount() {
        Fixture f = new Fixture();
        UserAccount account = account(1, "hoang", AccountStatusEnum.ACTIVE);
        authenticateSuccessfully(f, "hoang", "secret");
        when(f.accountRepository.findByUsername("hoang")).thenReturn(Optional.of(account));
        when(f.authorityService.resolve(account)).thenReturn(snapshot(account));
        when(f.jwtTokenService.createAccessToken("hoang")).thenReturn("access-token");
        when(f.refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthService.Session result = f.service.handleLogin(new AuthDTO.LoginRequest("hoang", "secret"));

        assertEquals("access-token", result.response().accessToken());
        assertEquals("hoang", result.response().account().username());
        assertEquals("refresh_token", result.cookie().getName());
        assertTrue(result.cookie().isHttpOnly());
        assertEquals("/auth", result.cookie().getPath());
        assertEquals(3600L, result.cookie().getMaxAge().getSeconds());
        verify(f.refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    @DisplayName("Function52 · UTCID02 – Username có hoa và khoảng trắng")
    void function52_utcid02_normalizesUsernameBeforeAuthenticationAndLookup() {
        Fixture f = new Fixture();
        UserAccount account = account(1, "hoang", AccountStatusEnum.ACTIVE);
        authenticateSuccessfully(f, "hoang", "secret");
        when(f.accountRepository.findByUsername("hoang")).thenReturn(Optional.of(account));
        when(f.authorityService.resolve(account)).thenReturn(snapshot(account));
        when(f.jwtTokenService.createAccessToken("hoang")).thenReturn("access-token");
        when(f.refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        f.service.handleLogin(new AuthDTO.LoginRequest(" HoAng ", "secret"));

        verify(f.authenticationManager).authenticate(argThat(auth -> "hoang".equals(auth.getPrincipal())));
        verify(f.accountRepository).findByUsername("hoang");
    }

    @Test
    @DisplayName("Function52 · UTCID03 – Mật khẩu hoặc username sai")
    void function52_utcid03_rejectsInvalidCredentialsWithoutCreatingRefreshToken() {
        Fixture f = new Fixture();
        when(f.authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
            .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThrows(BadCredentialsException.class,
            () -> f.service.handleLogin(new AuthDTO.LoginRequest("hoang", "wrong")));
        verifyNoInteractions(f.accountRepository, f.authorityService, f.jwtTokenService, f.refreshTokenRepository);
    }

    @Test
    @DisplayName("Function52 · UTCID04 – Tài khoản không hoạt động")
    void function52_utcid04_rejectsDisabledAccountWithoutCreatingSession() {
        Fixture f = new Fixture();
        UserAccount account = account(1, "disabled", AccountStatusEnum.DISABLED);
        authenticateSuccessfully(f, "disabled", "secret");
        when(f.accountRepository.findByUsername("disabled")).thenReturn(Optional.of(account));
        when(f.authorityService.resolve(account)).thenReturn(snapshot(account));

        assertThrows(BadCredentialsException.class,
            () -> f.service.handleLogin(new AuthDTO.LoginRequest("disabled", "secret")));
        verify(f.jwtTokenService, never()).createAccessToken(anyString());
        verify(f.refreshTokenRepository, never()).save(any(RefreshToken.class));
    }

    @Test
    @DisplayName("Function52 · UTCID05 – Không tìm thấy tài khoản sau xác thực")
    void function52_utcid05_rejectsAccountNotFoundAfterAuthentication() {
        Fixture f = new Fixture();
        authenticateSuccessfully(f, "missing", "secret");
        when(f.accountRepository.findByUsername("missing")).thenReturn(Optional.empty());

        assertThrows(BadCredentialsException.class,
            () -> f.service.handleLogin(new AuthDTO.LoginRequest("missing", "secret")));
        verify(f.refreshTokenRepository, never()).save(any(RefreshToken.class));
    }

    @Test
    @DisplayName("Function53 · UTCID01 – Refresh token hợp lệ")
    void function53_utcid01_rotatesValidRefreshTokenAndCreatesNewSession() {
        Fixture f = new Fixture();
        UserAccount account = account(1, "hoang", AccountStatusEnum.ACTIVE);
        RefreshToken old = refreshToken("old-refresh", account, Instant.now().plusSeconds(600), false);
        when(f.refreshTokenRepository.findByTokenWithAccount("old-refresh")).thenReturn(Optional.of(old));
        when(f.authorityService.resolve(account)).thenReturn(snapshot(account));
        when(f.jwtTokenService.createAccessToken("hoang")).thenReturn("access-token");
        when(f.refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthService.Session result = f.service.handleRefresh("old-refresh");

        assertEquals("access-token", result.response().accessToken());
        verify(f.refreshTokenRepository).deleteByToken("old-refresh");
        verify(f.refreshTokenRepository).save(argThat(token ->
            token.getAccount() == account && !token.isRevoked() && token.getExpiryDate().isAfter(Instant.now())));
    }

    @Test
    @DisplayName("Function53 · UTCID02 – Token null hoặc blank")
    void function53_utcid02_rejectsMissingRefreshToken() {
        Fixture f = new Fixture();
        assertThrows(BadCredentialsException.class, () -> f.service.handleRefresh(null));
        assertThrows(BadCredentialsException.class, () -> f.service.handleRefresh("   "));
        verifyNoInteractions(f.refreshTokenRepository);
    }

    @Test
    @DisplayName("Function53 · UTCID03 – Token không tồn tại/đã thu hồi")
    void function53_utcid03_rejectsUnknownOrRevokedRefreshToken() {
        Fixture f = new Fixture();
        UserAccount account = account(1, "hoang", AccountStatusEnum.ACTIVE);
        RefreshToken revoked = refreshToken("revoked", account, Instant.now().plusSeconds(600), true);
        when(f.refreshTokenRepository.findByTokenWithAccount("unknown")).thenReturn(Optional.empty());
        when(f.refreshTokenRepository.findByTokenWithAccount("revoked")).thenReturn(Optional.of(revoked));

        assertThrows(BadCredentialsException.class, () -> f.service.handleRefresh("unknown"));
        assertThrows(BadCredentialsException.class, () -> f.service.handleRefresh("revoked"));
        verify(f.refreshTokenRepository, never()).deleteByToken(anyString());
    }

    @Test
    @DisplayName("Function53 · UTCID04 – Token hết hạn")
    void function53_utcid04_rejectsExpiredRefreshToken() {
        Fixture f = new Fixture();
        UserAccount account = account(1, "hoang", AccountStatusEnum.ACTIVE);
        RefreshToken expired = refreshToken("expired", account, Instant.now().minusSeconds(1), false);
        when(f.refreshTokenRepository.findByTokenWithAccount("expired")).thenReturn(Optional.of(expired));
        assertThrows(BadCredentialsException.class, () -> f.service.handleRefresh("expired"));
        verify(f.refreshTokenRepository, never()).deleteByToken(anyString());
    }

    @Test
    @DisplayName("Function53 · UTCID05 – Tài khoản INACTIVE")
    void function53_utcid05_rejectsRefreshTokenForDisabledAccount() {
        Fixture f = new Fixture();
        UserAccount account = account(1, "disabled", AccountStatusEnum.DISABLED);
        RefreshToken token = refreshToken("disabled-token", account, Instant.now().plusSeconds(600), false);
        when(f.refreshTokenRepository.findByTokenWithAccount("disabled-token")).thenReturn(Optional.of(token));
        assertThrows(BadCredentialsException.class, () -> f.service.handleRefresh("disabled-token"));
        verify(f.authorityService, never()).resolve(any(UserAccount.class));
        verify(f.refreshTokenRepository, never()).save(any(RefreshToken.class));
    }

    @Test
    @DisplayName("Function54 · UTCID01 – Logout có token")
    void function54_utcid01_deletesProvidedRefreshTokenAndReturnsExpiredCookie() {
        Fixture f = new Fixture();
        var cookie = f.service.handleLogout("refresh-value");
        verify(f.refreshTokenRepository).deleteByToken("refresh-value");
        assertEquals("refresh_token", cookie.getName());
        assertEquals("", cookie.getValue());
        assertEquals(0L, cookie.getMaxAge().getSeconds());
        assertTrue(cookie.isHttpOnly());
    }

    @Test
    @DisplayName("Function54 · UTCID02 – Logout không có token")
    void function54_utcid02_handlesNullTokenWithoutRepositoryDelete() {
        Fixture f = new Fixture();
        var cookie = f.service.handleLogout(null);
        verify(f.refreshTokenRepository, never()).deleteByToken(anyString());
        assertEquals(0L, cookie.getMaxAge().getSeconds());
    }

    @Test
    @DisplayName("Function54 · UTCID03 – Logout token blank")
    void function54_utcid03_handlesBlankTokenWithoutRepositoryDelete() {
        Fixture f = new Fixture();
        var cookie = f.service.handleLogout("   ");
        verify(f.refreshTokenRepository, never()).deleteByToken(anyString());
        assertEquals("", cookie.getValue());
    }

    @Test
    @DisplayName("Function55 · UTCID01 – Tài khoản hiện hành hợp lệ")
    void function55_utcid01_returnsCurrentAccountAndResolvedPermissions() {
        Fixture f = new Fixture();
        UserAccount account = account(1, "hoang", AccountStatusEnum.ACTIVE);
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("hoang", "n/a"));
        when(f.authorityService.loadActive("hoang")).thenReturn(snapshot(account));
        when(f.accountRepository.findByUsername("hoang")).thenReturn(Optional.of(account));

        AccountDTO.Response result = f.service.handleGetCurrentAccount();

        assertEquals("hoang", result.username());
        assertEquals(Set.of("WAREHOUSE_STAFF"), result.roleNames());
        assertEquals(Set.of("VIEW_INVENTORY"), result.permissionNames());
    }

    @Test
    @DisplayName("Function55 · UTCID02 – Không có authentication")
    void function55_utcid02_rejectsMissingAuthenticationWithSecurityException() {
        Fixture f = new Fixture();
        SecurityContextHolder.clearContext();

        assertThrows(BadCredentialsException.class, f.service::handleGetCurrentAccount);
    }

    @Test
    @DisplayName("Function55 · UTCID03 – Username không có tài khoản")
    void function55_utcid03_rejectsMissingAccountForAuthenticatedPrincipal() {
        Fixture f = new Fixture();
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("missing", "n/a"));
        when(f.authorityService.loadActive("missing")).thenReturn(
            new AuthorityService.Snapshot(99L, "missing", "Missing", "encoded", AccountStatusEnum.ACTIVE,
                Set.of(), Set.of()));
        when(f.accountRepository.findByUsername("missing")).thenReturn(Optional.empty());

        assertThrows(BadCredentialsException.class, f.service::handleGetCurrentAccount);
    }

    @Test
    @DisplayName("Function55 · UTCID04 – Tài khoản không ACTIVE")
    void function55_utcid04_rejectsDisabledAccountThroughAuthorityService() {
        Fixture f = new Fixture();
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("disabled", "n/a"));
        when(f.authorityService.loadActive("disabled"))
            .thenThrow(new org.springframework.security.authentication.DisabledException("disabled"));

        assertThrows(org.springframework.security.authentication.DisabledException.class,
            f.service::handleGetCurrentAccount);
        verify(f.accountRepository, never()).findByUsername(anyString());
    }
}
